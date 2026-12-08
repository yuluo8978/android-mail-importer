package com.railtrace.mailimporter.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    @Query("SELECT * FROM mail_accounts ORDER BY createdAt")
    fun observeAccounts(): Flow<List<MailAccountEntity>>

    @Query("SELECT * FROM mail_accounts ORDER BY createdAt")
    suspend fun getAccounts(): List<MailAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: MailAccountEntity)

    @Query("UPDATE mail_accounts SET encryptedAuthCode = :newValue WHERE id = :accountId AND encryptedAuthCode = :oldValue")
    suspend fun replaceCredential(accountId: String, oldValue: String, newValue: String): Int

    @Query("DELETE FROM mail_accounts WHERE id = :accountId")
    suspend fun deleteAccount(accountId: String)

    @Query("DELETE FROM message_index WHERE accountId = :accountId")
    suspend fun deleteMessages(accountId: String)

    @Query("DELETE FROM message_index WHERE accountId = :accountId AND folderName = :folderName")
    suspend fun deleteMessages(accountId: String, folderName: String)

    @Query("DELETE FROM scan_cursors WHERE accountId = :accountId")
    suspend fun deleteCursors(accountId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<MessageIndexEntity>)

    @Query("SELECT * FROM message_index ORDER BY receivedAt")
    suspend fun getMessages(): List<MessageIndexEntity>

    @Query("SELECT * FROM scan_cursors WHERE accountId = :accountId AND folderName = :folderName")
    suspend fun getCursor(accountId: String, folderName: String): ScanCursorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCursors(cursors: List<ScanCursorEntity>)
}
