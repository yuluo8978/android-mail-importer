package com.railtrace.mailimporter.mail

import com.railtrace.mailimporter.diagnostics.Diagnostics
import com.railtrace.mailimporter.model.JourneyDraft
import com.railtrace.mailimporter.model.ParsedTicket
import com.railtrace.mailimporter.model.ReviewJourney
import com.railtrace.mailimporter.model.ScanProgress
import com.railtrace.mailimporter.model.TicketEventType
import com.railtrace.mailimporter.parser.JourneyParser
import com.railtrace.mailimporter.parser.TicketReconciler
import com.railtrace.mailimporter.security.CryptoManager
import com.railtrace.mailimporter.storage.AccountRepository
import com.railtrace.mailimporter.storage.AppDao
import com.railtrace.mailimporter.storage.MessageIndexEntity
import com.railtrace.mailimporter.storage.PayloadCodec
import com.railtrace.mailimporter.storage.ScanCursorEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.time.Instant

class ScanRepository(
    private val accounts: AccountRepository,
    private val dao: AppDao,
    private val gateway: MailGateway,
    private val crypto: CryptoManager,
    private val diagnostics: Diagnostics,
) {
    suspend fun scanAll(
        temporaryAuthCodes: Map<String, String> = emptyMap(),
        folderSelections: Map<String, Set<String>> = emptyMap(),
        from: Instant? = null,
        forceFull: Boolean = false,
        onProgress: (ScanProgress) -> Unit,
    ): List<ReviewJourney> {
        val accountList = accounts.getAccounts()
        require(accountList.isNotEmpty()) { "请先添加邮箱账号" }
        accountList.forEachIndexed { accountIndex, account ->
            val authCode = account.savedAuthCode.ifBlank {
                temporaryAuthCodes[account.id].orEmpty()
            }
            require(authCode.isNotBlank()) { "${account.displayName} 需要输入授权码" }
            if (forceFull) {
                dao.deleteMessages(account.id)
                dao.deleteCursors(account.id)
            }
            val credentials = MailCredentials(account.provider, account.email, authCode, accountId = account.id)
            val defaultFolders = retry { gateway.listFolders(credentials) }
                .filter { it.defaultSelected }
                .map { it.fullName }
                .toSet()
            val folders = folderSelections[account.id] ?: defaultFolders
            require(folders.isNotEmpty()) { "${account.displayName} 未选择可扫描的邮件夹" }
            val cursorMap = folders.associateWith { folder ->
                dao.getCursor(account.id, folder)?.let {
                    MailCursor(it.uidValidity, it.lastUid)
                } ?: MailCursor(0, 0)
            }
            diagnostics.info(
                "scan/account-start",
                mapOf("provider" to account.provider.name, "folderCount" to folders.size),
            )
            val mailReadStarted = System.nanoTime()
            val result = retry {
                gateway.scan(
                    credentials = credentials,
                    folderNames = folders,
                    cursors = cursorMap,
                    from = from,
                    forceFull = forceFull,
                ) { folder, processed, total ->
                    onProgress(
                        ScanProgress(
                            accountIndex = accountIndex + 1,
                            accountCount = accountList.size,
                            folder = folder,
                            processed = processed,
                            candidates = total,
                            message = "正在读取 ${account.displayName}",
                        ),
                    )
                }
            }
            diagnostics.info(
                "scan/mail-read-complete",
                mapOf(
                    "provider" to account.provider.name,
                    "messageCount" to result.messages.size,
                    "elapsedMs" to elapsedMillis(mailReadStarted),
                ),
            )
            result.cursors.forEach { (folder, cursor) ->
                val previous = cursorMap[folder]
                if (previous != null && previous.uidValidity != 0L &&
                    previous.uidValidity != cursor.uidValidity
                ) {
                    dao.deleteMessages(account.id, folder)
                    diagnostics.info(
                        "scan/uidvalidity-changed",
                        mapOf("provider" to account.provider.name, "folder" to folder),
                    )
                }
            }
            val parseStarted = System.nanoTime()
            val entities = parseMessages(
                accountId = account.id,
                accountIndex = accountIndex,
                accountCount = accountList.size,
                accountDisplayName = account.displayName,
                messages = result.messages,
                onProgress = onProgress,
            )
            if (entities.isNotEmpty()) dao.upsertMessages(entities)
            diagnostics.info(
                "scan/parse-complete",
                mapOf(
                    "provider" to account.provider.name,
                    "messageCount" to result.messages.size,
                    "elapsedMs" to elapsedMillis(parseStarted),
                ),
            )
            val cursorEntities = result.cursors.map { (folder, cursor) ->
                ScanCursorEntity(
                    accountId = account.id,
                    folderName = folder,
                    uidValidity = cursor.uidValidity,
                    lastUid = cursor.lastUid,
                    updatedAt = Instant.now().toEpochMilli(),
                )
            }
            if (cursorEntities.isNotEmpty()) dao.upsertCursors(cursorEntities)
            diagnostics.info(
                "scan/account-complete",
                mapOf("provider" to account.provider.name, "messageCount" to result.messages.size),
            )
        }
        return loadReviewJourneys()
    }

    suspend fun loadReviewJourneys(): List<ReviewJourney> = withContext(Dispatchers.Default) {
        val tickets = dao.getMessages().flatMap { entity ->
            runCatching { PayloadCodec.decode(crypto.decrypt(entity.encryptedPayload)) }
                .onFailure {
                    diagnostics.error(
                        "cache/decode-failed",
                        it,
                        mapOf("status" to entity.parseStatus),
                    )
                }
                .getOrDefault(emptyList())
        }
        val reviews = TicketReconciler.reconcile(tickets) { ticket, reason ->
            diagnostics.info(
                "reconcile/ignored-event",
                mapOf(
                    "uid" to ticket.sourceKey.substringAfterLast('|'),
                    "eventType" to ticket.eventType.name,
                    "orderNumberPresent" to ticket.orderNumber.isNotBlank(),
                    "journeyValid" to ticket.journey.isValid,
                    "missingFields" to missingRequiredFields(ticket.journey).joinToString("|"),
                    "reason" to reason,
                ),
            )
        }
        diagnostics.info(
            "reconcile/complete",
            mapOf(
                "ticketCount" to tickets.size,
                "reviewCount" to reviews.size,
                "selectedCount" to reviews.count { it.selected },
                "excludedCount" to reviews.count { it.excludedReason.isNotBlank() },
                "invalidCount" to reviews.count { !it.journey.isValid },
            ),
        )
        reviews.filter { it.excludedReason.isNotBlank() }.forEachIndexed { index, review ->
            val source = tickets.firstOrNull {
                it.messageDate == review.messageDate && it.journey == review.journey
            }
            diagnostics.info(
                "reconcile/anomaly",
                mapOf(
                    "anomalyIndex" to index + 1,
                    "uid" to source?.sourceKey?.substringAfterLast('|').orEmpty(),
                    "eventType" to source?.eventType?.name.orEmpty(),
                    "orderNumberPresent" to !source?.orderNumber.isNullOrBlank(),
                    "journeyValid" to review.journey.isValid,
                    "missingFields" to missingRequiredFields(review.journey).joinToString("|"),
                    "reason" to review.excludedReason,
                ),
            )
        }
        reviews
    }

    private suspend fun parseMessages(
        accountId: String,
        accountIndex: Int,
        accountCount: Int,
        accountDisplayName: String,
        messages: List<MailContent>,
        onProgress: (ScanProgress) -> Unit,
    ): List<MessageIndexEntity> = coroutineScope {
        val tasks = messages.mapIndexed { messageIndex, message ->
            async(Dispatchers.Default) {
                val journeys = JourneyParser.parse(message.body, message.receivedAt)
                val event = JourneyParser.classifyEvent(message.body)
                val orderNumber = JourneyParser.extractOrderNumber(message.body)
                val tickets = journeys.map { journey ->
                    ParsedTicket(
                        sourceKey = message.sourceKey,
                        accountId = accountId,
                        messageDate = message.receivedAt,
                        messageIdHash = message.messageIdHash,
                        orderNumber = orderNumber,
                        eventType = event,
                        journey = journey,
                    )
                }
                ParsedMessage(
                    index = messageIndex,
                    source = message,
                    journeys = journeys,
                    event = event,
                    orderNumber = orderNumber,
                    tickets = tickets,
                    encodedPayload = PayloadCodec.encode(tickets),
                )
            }
        }
        val parsed = tasks.map { task ->
            task.await().also { item ->
                logParsedMessage(item)
                onProgress(
                    ScanProgress(
                        accountIndex = accountIndex + 1,
                        accountCount = accountCount,
                        folder = item.source.folderName,
                        processed = item.index + 1,
                        candidates = messages.size,
                        recognized = item.tickets.count { it.journey.isValid },
                        message = "正在解析 $accountDisplayName",
                    ),
                )
            }
        }
        withContext(Dispatchers.IO) {
            parsed.map { item ->
                MessageIndexEntity(
                    sourceKey = item.source.sourceKey,
                    accountId = accountId,
                    folderName = item.source.folderName,
                    uidValidity = item.source.uidValidity,
                    uid = item.source.uid,
                    messageIdHash = item.source.messageIdHash,
                    receivedAt = item.source.receivedAt.toEpochMilli(),
                    encryptedPayload = crypto.encrypt(item.encodedPayload),
                    parseStatus = if (item.tickets.any { it.journey.isValid }) {
                        "recognized"
                    } else {
                        "failed"
                    },
                )
            }
        }
    }

    private fun logParsedMessage(item: ParsedMessage) {
        diagnostics.info(
            "parse/message",
            mapOf(
                "folder" to item.source.folderName,
                "uid" to item.source.uid,
                "messageIndex" to item.index + 1,
                "receivedAt" to item.source.receivedAt,
                "eventType" to item.event.name,
                "orderNumberPresent" to item.orderNumber.isNotBlank(),
                "journeyCount" to item.journeys.size,
                "validJourneyCount" to item.journeys.count { it.isValid },
            ),
        )
        item.journeys.forEachIndexed { journeyIndex, journey ->
            val missingFields = missingRequiredFields(journey)
            if (missingFields.isNotEmpty() || journey.warnings.isNotEmpty()) {
                diagnostics.info(
                    "parse/anomaly",
                    mapOf(
                        "folder" to item.source.folderName,
                        "uid" to item.source.uid,
                        "messageIndex" to item.index + 1,
                        "journeyIndex" to journeyIndex + 1,
                        "eventType" to item.event.name,
                        "orderNumberPresent" to item.orderNumber.isNotBlank(),
                        "passengerPresent" to journey.passengerName.isNotBlank(),
                        "missingFields" to missingFields.joinToString("|"),
                        "warnings" to journey.warnings.joinToString("|"),
                    ),
                )
            }
        }
    }

    private fun elapsedMillis(startedAt: Long): Long =
        (System.nanoTime() - startedAt) / 1_000_000L

    private data class ParsedMessage(
        val index: Int,
        val source: MailContent,
        val journeys: List<JourneyDraft>,
        val event: TicketEventType,
        val orderNumber: String,
        val tickets: List<ParsedTicket>,
        val encodedPayload: String,
    )

    private fun missingRequiredFields(journey: com.railtrace.mailimporter.model.JourneyDraft): List<String> =
        buildList {
            if (journey.travelDate.isBlank()) add("travelDate")
            if (journey.trainNo.isBlank()) add("trainNo")
            if (journey.departureStation.isBlank()) add("departureStation")
            if (journey.arrivalStation.isBlank()) add("arrivalStation")
        }

    private suspend fun <T> retry(block: suspend () -> T): T {
        var last: Throwable? = null
        repeat(3) { attempt ->
            try {
                return block()
            } catch (error: Throwable) {
                last = error
                diagnostics.error("mail/retry", error, mapOf("attempt" to attempt + 1))
                if (attempt < 2) kotlinx.coroutines.delay(1_000L shl attempt)
            }
        }
        throw last ?: IllegalStateException("邮箱操作失败")
    }
}
