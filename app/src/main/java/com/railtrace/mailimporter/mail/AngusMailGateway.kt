package com.railtrace.mailimporter.mail

import com.railtrace.mailimporter.model.MailFolderInfo
import jakarta.mail.FetchProfile
import jakarta.mail.Folder
import jakarta.mail.Message
import jakarta.mail.Multipart
import jakarta.mail.Part
import jakarta.mail.Session
import jakarta.mail.Store
import jakarta.mail.UIDFolder
import jakarta.mail.internet.InternetAddress
import jakarta.mail.search.AndTerm
import jakarta.mail.search.ComparisonTerm
import jakarta.mail.search.FromStringTerm
import jakarta.mail.search.ReceivedDateTerm
import jakarta.mail.search.SearchTerm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.eclipse.angus.mail.imap.IMAPStore
import org.jsoup.Jsoup
import java.security.MessageDigest
import java.time.Instant
import java.util.Date
import java.util.Properties

class AngusMailGateway(private val accounts: com.railtrace.mailimporter.storage.AccountRepository? = null) : MailGateway {
    override suspend fun testConnection(credentials: MailCredentials): Unit = withContext(Dispatchers.IO) {
        withStore(credentials) { store ->
            store.defaultFolder.list("*")
        }
        Unit
    }

    override suspend fun listFolders(
        credentials: MailCredentials,
    ): List<MailFolderInfo> = withContext(Dispatchers.IO) {
        withStore(credentials) { store ->
            store.defaultFolder.list("*")
                .filter { it.type and Folder.HOLDS_MESSAGES != 0 }
                .map { folder ->
                    val lowered = folder.fullName.lowercase()
                    val excluded = listOf(
                        "sent",
                        "draft",
                        "trash",
                        "spam",
                        "junk",
                        "已发送",
                        "草稿",
                        "垃圾",
                        "删除",
                    ).any(lowered::contains)
                    MailFolderInfo(
                        fullName = folder.fullName,
                        displayName = folder.name,
                        selectable = true,
                        defaultSelected = !excluded,
                    )
                }
                .sortedWith(compareByDescending<MailFolderInfo> { it.fullName.equals("INBOX", true) }
                    .thenBy { it.displayName })
        }
    }

    override suspend fun scan(
        credentials: MailCredentials,
        folderNames: Set<String>,
        cursors: Map<String, MailCursor>,
        from: Instant?,
        forceFull: Boolean,
        onProgress: (folder: String, processed: Int, total: Int) -> Unit,
    ): MailScanResult = withContext(Dispatchers.IO) {
        withStore(credentials) { store ->
            val messages = mutableListOf<MailContent>()
            val updatedCursors = mutableMapOf<String, MailCursor>()
            folderNames.forEach { folderName ->
                val folder = store.getFolder(folderName)
                if (!folder.exists() || folder.type and Folder.HOLDS_MESSAGES == 0) return@forEach
                folder.open(Folder.READ_ONLY)
                try {
                    val uidFolder = folder as? UIDFolder
                        ?: error("邮箱文件夹不支持 UID：$folderName")
                    val uidValidity = uidFolder.uidValidity
                    val cursor = cursors[folderName]
                    val canUseCursor = !forceFull && cursor?.uidValidity == uidValidity
                    val found = runCatching {
                        folder.search(candidateSearchTerm(from))
                    }.getOrElse {
                        folder.messages.filter { message ->
                            isCandidate(message) &&
                                (from == null || messageDate(message).toInstant() >= from)
                        }.toTypedArray()
                    }
                    val candidates = found
                        .map { it to uidFolder.getUID(it) }
                        .filter { (_, uid) -> !canUseCursor || uid > (cursor?.lastUid ?: 0L) }
                        .sortedBy { (_, uid) -> uid }
                    val profile = FetchProfile().apply {
                        add(FetchProfile.Item.ENVELOPE)
                        add(FetchProfile.Item.CONTENT_INFO)
                        add(UIDFolder.FetchProfileItem.UID)
                        add("Message-ID")
                    }
                    candidates.chunked(BATCH_SIZE).forEach { chunk ->
                        folder.fetch(chunk.map { it.first }.toTypedArray(), profile)
                        chunk.forEach { (message, uid) ->
                            if (isCandidate(message)) {
                                val body = extractBody(message).take(MAX_BODY_CHARS)
                                val messageId = message.getHeader("Message-ID")
                                    ?.firstOrNull()
                                    .orEmpty()
                                    .ifBlank { "$folderName|$uidValidity|$uid" }
                                messages += MailContent(
                                    sourceKey = "${credentials.email.hashCode()}|$folderName|$uidValidity|$uid",
                                    folderName = folderName,
                                    uidValidity = uidValidity,
                                    uid = uid,
                                    messageIdHash = sha256(messageId),
                                    receivedAt = messageDate(message).toInstant(),
                                    body = body,
                                )
                            }
                            onProgress(folderName, messages.size, candidates.size)
                        }
                    }
                    val lastUid = maxOf(
                        cursor?.takeIf { it.uidValidity == uidValidity }?.lastUid ?: 0L,
                        candidates.maxOfOrNull { it.second } ?: 0L,
                    )
                    updatedCursors[folderName] = MailCursor(uidValidity, lastUid)
                } finally {
                    if (folder.isOpen) folder.close(false)
                }
            }
            MailScanResult(messages, updatedCursors)
        }
    }

    private fun connect(credentials: MailCredentials): Store {
        require(credentials.email.isNotBlank()) { "邮箱地址不能为空" }
        require(credentials.authCode.isNotBlank()) { "请填写邮箱客户端授权码" }
        val properties = Properties().apply {
            setProperty("mail.store.protocol", "imaps")
            setProperty("mail.imaps.ssl.enable", "true")
            setProperty("mail.imaps.ssl.checkserveridentity", "true")
            setProperty("mail.imaps.peek", "true")
            setProperty("mail.imaps.partialfetch", "false")
            setProperty("mail.imaps.fetchsize", MAX_BODY_CHARS.toString())
            setProperty("mail.imaps.connectiontimeout", "20000")
            setProperty("mail.imaps.timeout", "30000")
            setProperty("mail.imaps.writetimeout", "30000")
            if (credentials.provider == com.railtrace.mailimporter.model.MailProvider.OUTLOOK) {
                setProperty("mail.imaps.auth.mechanisms", "XOAUTH2")
            }
        }
        val store = Session.getInstance(properties).getStore("imaps")
        store.connect(
            credentials.provider.host,
            credentials.provider.port,
            credentials.email,
            credentials.authCode,
        )
        if (credentials.provider.requiresId && store is IMAPStore) {
            store.id(
                mapOf(
                    "name" to "railtrace-mail-importer",
                    "version" to com.railtrace.mailimporter.BuildConfig.VERSION_NAME,
                    "vendor" to "railtrace",
                    "support-email" to "local-only",
                ),
            )
        }
        return store
    }

    private suspend inline fun <T> withStore(credentials: MailCredentials, block: (Store) -> T): T {
        val resolved = if (credentials.provider == com.railtrace.mailimporter.model.MailProvider.OUTLOOK && !credentials.isAccessToken) {
            val refreshToken = credentials.accountId?.let { accounts?.getRefreshToken(it) } ?: credentials.authCode
            val tokens = MicrosoftOAuth.refresh(refreshToken)
            credentials.accountId?.let { accounts?.updateRefreshToken(it, refreshToken, tokens.refreshToken) }
            credentials.copy(authCode = tokens.accessToken, isAccessToken = true)
        } else credentials
        val store = connect(resolved)
        return try {
            block(store)
        } finally {
            if (store.isConnected) store.close()
        }
    }

    private fun candidateSearchTerm(from: Instant?): SearchTerm {
        val candidate = FromStringTerm(OFFICIAL_SENDER)
        return if (from == null) {
            candidate
        } else {
            AndTerm(
                candidate,
                ReceivedDateTerm(ComparisonTerm.GE, Date.from(from)),
            )
        }
    }

    private fun isCandidate(message: Message): Boolean =
        message.from?.any { address ->
            val mailbox = (address as? InternetAddress)?.address ?: address.toString()
            mailbox.equals(OFFICIAL_SENDER, ignoreCase = true)
        } == true

    internal fun extractBody(part: Part): String {
        val disposition = part.disposition.orEmpty()
        if (disposition.equals(Part.ATTACHMENT, ignoreCase = true)) return ""
        return when {
            part.isMimeType("text/plain") -> part.content?.toString().orEmpty()
            part.isMimeType("text/html") -> htmlToText(part.content?.toString().orEmpty())
            part.isMimeType("multipart/alternative") -> {
                val multipart = part.content as? Multipart ?: return ""
                val parts = (0 until multipart.count)
                    .map(multipart::getBodyPart)
                    .filterNot { it.disposition.orEmpty().equals(Part.ATTACHMENT, true) }
                val preferred = parts.filter { it.isMimeType("text/plain") } +
                    parts.filter { it.isMimeType("text/html") } +
                    parts.filterNot {
                        it.isMimeType("text/plain") || it.isMimeType("text/html")
                    }
                preferred.firstNotNullOfOrNull { candidate ->
                    extractBody(candidate).takeIf(String::isNotBlank)
                }.orEmpty()
            }
            part.isMimeType("multipart/*") -> {
                val multipart = part.content as? Multipart ?: return ""
                buildString {
                    for (index in 0 until multipart.count) {
                        val child = multipart.getBodyPart(index)
                        if (!child.disposition.orEmpty().equals(Part.ATTACHMENT, true)) {
                            appendLine(extractBody(child))
                        }
                        if (length >= MAX_BODY_CHARS) break
                    }
                }
            }
            part.isMimeType("message/rfc822") -> (part.content as? Part)?.let(::extractBody).orEmpty()
            else -> ""
        }
    }

    private fun messageDate(message: Message): Date =
        message.receivedDate ?: message.sentDate ?: Date(0)

    internal fun htmlToText(html: String): String = Jsoup.parse(html).wholeText()

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray())
        .joinToString("") { "%02x".format(it) }

    private companion object {
        const val BATCH_SIZE = 25
        const val MAX_BODY_CHARS = 2 * 1024 * 1024
        const val OFFICIAL_SENDER = "12306@rails.com.cn"
    }
}
