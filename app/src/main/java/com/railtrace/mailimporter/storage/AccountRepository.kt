package com.railtrace.mailimporter.storage

import com.railtrace.mailimporter.model.MailProvider
import com.railtrace.mailimporter.security.CryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

data class MailAccount(
    val id: String,
    val provider: MailProvider,
    val displayName: String,
    val email: String,
    val savedAuthCode: String,
    val rememberAuthCode: Boolean,
)

class AccountRepository(
    private val dao: AppDao,
    private val crypto: CryptoManager,
) {
    fun observeAccounts(): Flow<List<MailAccount>> =
        dao.observeAccounts().map { accounts -> accounts.map(::decrypt) }

    suspend fun getAccounts(): List<MailAccount> = dao.getAccounts().map(::decrypt)

    suspend fun save(
        id: String? = null,
        provider: MailProvider,
        displayName: String,
        email: String,
        authCode: String,
        rememberAuthCode: Boolean,
    ) {
        val accountId = id ?: UUID.randomUUID().toString()
        dao.upsertAccount(
            MailAccountEntity(
                id = accountId,
                provider = provider.name,
                displayName = displayName.ifBlank { provider.displayName },
                encryptedEmail = crypto.encrypt(email.trim()),
                encryptedAuthCode = if (rememberAuthCode) crypto.encrypt(authCode.trim()) else "",
                rememberAuthCode = rememberAuthCode,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun getRefreshToken(accountId: String): String? =
        dao.getAccounts().firstOrNull { it.id == accountId }?.let { crypto.decrypt(it.encryptedAuthCode) }

    suspend fun updateRefreshToken(accountId: String, oldToken: String, newToken: String) {
        val entity = dao.getAccounts().firstOrNull { it.id == accountId } ?: return
        if (crypto.decrypt(entity.encryptedAuthCode) == oldToken) {
            dao.replaceCredential(accountId, entity.encryptedAuthCode, crypto.encrypt(newToken))
        }
    }

    suspend fun delete(accountId: String) {
        dao.deleteMessages(accountId)
        dao.deleteCursors(accountId)
        dao.deleteAccount(accountId)
    }

    private fun decrypt(entity: MailAccountEntity): MailAccount = MailAccount(
        id = entity.id,
        provider = MailProvider.valueOf(entity.provider),
        displayName = entity.displayName,
        email = crypto.decrypt(entity.encryptedEmail),
        savedAuthCode = crypto.decrypt(entity.encryptedAuthCode),
        rememberAuthCode = entity.rememberAuthCode,
    )
}

