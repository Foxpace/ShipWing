package com.tomasrepcik.shipwing.feature.accounts.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.core.security.DataEncryption
import com.tomasrepcik.shipwing.core.security.EncryptionKey
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import com.tomasrepcik.shipwing.feature.accounts.data.local.toDomain
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class RoomAccountRepository(
    private val dao: AccountDao,
    private val encryption: DataEncryption,
    private val dispatchers: DispatchersProvider,
) : AccountRepository {
    private val credentialCodec = AccountCredentialCodec()

    override fun observeAccounts(): Flow<AppResult<List<AccountProfile>>> = dao.observeAll()
        .map<List<AccountEntity>, AppResult<List<AccountProfile>>> { accounts ->
            AppResult.Success(accounts.map(AccountEntity::toDomain))
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(AppResult.Failure(accountStorageError(throwable)))
        }

    override suspend fun accounts(): AppResult<List<AccountProfile>> = withContext(dispatchers.io) {
        suspendAppResultOf(::accountStorageError) { dao.all().map(AccountEntity::toDomain) }
    }

    override suspend fun importServiceAccount(json: String): AppResult<AccountId> = withContext(dispatchers.io) {
        when (val credential = credentialCodec.serviceAccount(json)) {
            is AppResult.Success -> persist(AccountType.SERVICE_ACCOUNT, credential.value)
            is AppResult.Failure -> credential
        }
    }

    override suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId> =
        withContext(dispatchers.io) {
            when (val credential = credentialCodec.google(email, accessToken)) {
                is AppResult.Success -> persist(AccountType.GOOGLE, credential.value)
                is AppResult.Failure -> credential
            }
        }

    override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> =
        withContext(dispatchers.io) {
            val stored = suspendAppResultOf(::accountStorageError) { dao.account(accountId.value) }
            val entity = when (stored) {
                is AppResult.Success -> stored.value
                is AppResult.Failure -> return@withContext stored
            } ?: return@withContext AppResult.Failure(
                AppError(AppErrorCode.NOT_FOUND, "Account credential does not exist"),
            )
            when (
                val decrypted = encryption.decrypt(
                    EncryptionKey.ACCOUNT_CREDENTIAL,
                    entity.credentialEnvelope,
                    DataEncryption.associatedData(accountId.value),
                )
            ) {
                is AppResult.Success -> credentialCodec.decode(decrypted.value)
                is AppResult.Failure -> decrypted
            }
        }

    override suspend fun updateLabel(accountId: AccountId, label: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            if (label.isBlank()) {
                AppResult.Failure(AppError(AppErrorCode.VALIDATION, "Account label is blank"))
            } else {
                suspendAppResultOf(::accountStorageError) { dao.updateLabel(accountId.value, label.trim()) }
            }
        }

    override suspend fun disconnect(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::accountStorageError) { dao.disconnect(accountId.value) }
    }

    override suspend fun markSynced(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::accountStorageError) {
            dao.markSynced(accountId.value, System.currentTimeMillis())
        }
    }

    override suspend fun remove(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::accountStorageError) { dao.delete(accountId.value) }
    }

    private suspend fun persist(type: AccountType, credential: AccountCredential): AppResult<AccountId> {
        val existing = dao.accountByIdentity(type.name, credential.email)
        val accountId = AccountId(existing?.id ?: stableAccountId(type, credential.email))
        return when (
            val encrypted = encryption.encrypt(
                EncryptionKey.ACCOUNT_CREDENTIAL,
                credential.encode().toByteArray(StandardCharsets.UTF_8),
                DataEncryption.associatedData(accountId.value),
            )
        ) {
            is AppResult.Failure -> encrypted
            is AppResult.Success -> suspendAppResultOf(::accountStorageError) {
                val account = AccountEntity(
                    id = accountId.value,
                    label = credential.email,
                    type = type.name,
                    email = credential.email,
                    credentialEnvelope = encrypted.value,
                    isConnected = true,
                    lastSyncedAtEpochMillis = null,
                )
                AccountId(dao.reconnect(account).id)
            }
        }
    }

    private fun stableAccountId(type: AccountType, email: String): String = UUID.nameUUIDFromBytes(
        "${type.name}|${email.lowercase()}".toByteArray(StandardCharsets.UTF_8),
    ).toString()
}

internal fun accountStorageError(throwable: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Account storage operation failed",
    cause = throwable,
)
