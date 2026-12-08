package com.railtrace.mailimporter.mail

import com.railtrace.mailimporter.model.MailFolderInfo
import com.railtrace.mailimporter.model.MailProvider
import java.time.Instant

data class MailCredentials(
    val provider: MailProvider,
    val email: String,
    val authCode: String,
    val accountId: String? = null,
    val isAccessToken: Boolean = false,
)

data class MailCursor(
    val uidValidity: Long,
    val lastUid: Long,
)

data class MailContent(
    val sourceKey: String,
    val folderName: String,
    val uidValidity: Long,
    val uid: Long,
    val messageIdHash: String,
    val receivedAt: Instant,
    val body: String,
)

data class MailScanResult(
    val messages: List<MailContent>,
    val cursors: Map<String, MailCursor>,
)

interface MailGateway {
    suspend fun testConnection(credentials: MailCredentials)

    suspend fun listFolders(credentials: MailCredentials): List<MailFolderInfo>

    suspend fun scan(
        credentials: MailCredentials,
        folderNames: Set<String>,
        cursors: Map<String, MailCursor>,
        from: Instant? = null,
        forceFull: Boolean = false,
        onProgress: (folder: String, processed: Int, total: Int) -> Unit = { _, _, _ -> },
    ): MailScanResult
}

