package com.railtrace.mailimporter.storage

import androidx.room.Entity
import androidx.room.Index

@Entity(tableName = "mail_accounts", primaryKeys = ["id"])
data class MailAccountEntity(
    val id: String,
    val provider: String,
    val displayName: String,
    val encryptedEmail: String,
    val encryptedAuthCode: String,
    val rememberAuthCode: Boolean,
    val createdAt: Long,
)

@Entity(
    tableName = "message_index",
    primaryKeys = ["sourceKey"],
    indices = [
        Index("accountId"),
        Index(value = ["messageIdHash"], unique = false),
    ],
)
data class MessageIndexEntity(
    val sourceKey: String,
    val accountId: String,
    val folderName: String,
    val uidValidity: Long,
    val uid: Long,
    val messageIdHash: String,
    val receivedAt: Long,
    val encryptedPayload: String,
    val parseStatus: String,
)

@Entity(tableName = "scan_cursors", primaryKeys = ["accountId", "folderName"])
data class ScanCursorEntity(
    val accountId: String,
    val folderName: String,
    val uidValidity: Long,
    val lastUid: Long,
    val updatedAt: Long,
)

