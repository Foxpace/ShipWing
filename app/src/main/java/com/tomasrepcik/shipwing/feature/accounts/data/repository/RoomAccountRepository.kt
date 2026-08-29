package com.tomasrepcik.shipwing.feature.accounts.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.emitFailureOrThrowCancellation
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.Account
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.core.security.DataEncryption
import com.tomasrepcik.shipwing.core.security.EncryptionKey
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import com.tomasrepcik.shipwing.feature.accounts.data.local.toDomain
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class RoomAccountRepository(
    private val localAccounts: AccountDao,
    private val dataEncryption: DataEncryption,
    private val dispatchers: DispatchersProvider,
    private val clock: Clock,
) : AccountRepository {
    private val credentialCodec = AccountCredentialCodec()

    override fun observeAccounts(): Flow<AppResult<List<Account>>> = localAccounts.observeAll()
        .map<List<AccountEntity>, AppResult<List<Account>>> { localAccountEntities ->
            AppResult.Success(localAccountEntities.map(AccountEntity::toDomain))
        }.catch { throwable -> emitFailureOrThrowCancellation(throwable, ::mapAccountStorageError) }

    override suspend fun accounts(): AppResult<List<Account>> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapAccountStorageError) { localAccounts.all().map(AccountEntity::toDomain) }
    }

    override suspend fun importServiceAccount(json: String): AppResult<AccountId> = withContext(dispatchers.io) {
        when (val parsedCredentialResult = credentialCodec.decodeServiceAccount(json)) {
            is AppResult.Success -> persist(AccountType.SERVICE_ACCOUNT, parsedCredentialResult.value)
            is AppResult.Failure -> parsedCredentialResult
        }
    }

    override suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId> =
        withContext(dispatchers.io) {
            when (val parsedCredentialResult = credentialCodec.createGoogle(email, accessToken)) {
                is AppResult.Success -> persist(AccountType.GOOGLE, parsedCredentialResult.value)
                is AppResult.Failure -> parsedCredentialResult
            }
        }

    override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> =
        withContext(dispatchers.io) {
            val localAccountResult = runSuspendAsAppResult(::mapAccountStorageError) {
                localAccounts.account(accountId.value)
            }
            val localAccountEntity = when (localAccountResult) {
                is AppResult.Success -> localAccountResult.value
                is AppResult.Failure -> return@withContext localAccountResult
            } ?: return@withContext AppResult.Failure(
                AppError(AppErrorCode.NOT_FOUND, "Account credential does not exist"),
            )

            when (
                val decryptedCredentialResult = dataEncryption.decrypt(
                    EncryptionKey.ACCOUNT_CREDENTIAL,
                    localAccountEntity.encryptedCredential,
                    DataEncryption.encodeAssociatedData(accountId.value),
                )
            ) {
                is AppResult.Success -> credentialCodec.decode(decryptedCredentialResult.value)
                is AppResult.Failure -> decryptedCredentialResult
            }
        }

    override suspend fun updateLabel(accountId: AccountId, label: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            if (label.isBlank()) {
                AppResult.Failure(AppError(AppErrorCode.VALIDATION, "Account label is blank"))
            } else {
                runSuspendAsAppResult(::mapAccountStorageError) {
                    localAccounts.updateLabel(accountId.value, label.trim())
                }
            }
        }

    override suspend fun disconnect(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapAccountStorageError) { localAccounts.disconnect(accountId.value) }
    }

    override suspend fun markRefreshed(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapAccountStorageError) {
            localAccounts.markRefreshed(accountId.value, clock.millis())
        }
    }

    private suspend fun persist(type: AccountType, credential: AccountCredential): AppResult<AccountId> {
        val localExistingAccount = localAccounts.accountByIdentity(type.name, credential.email)
        val accountId = AccountId(localExistingAccount?.id ?: createStableAccountId(type, credential.email))
        val keyPreparationResult = prepareCredentialEncryptionKey()
        if (keyPreparationResult is AppResult.Failure) return keyPreparationResult

        return when (
            val encryptedCredentialResult = dataEncryption.encrypt(
                EncryptionKey.ACCOUNT_CREDENTIAL,
                credential.encode().toByteArray(StandardCharsets.UTF_8),
                DataEncryption.encodeAssociatedData(accountId.value),
            )
        ) {
            is AppResult.Failure -> encryptedCredentialResult
            is AppResult.Success -> runSuspendAsAppResult(::mapAccountStorageError) {
                val accountToWrite = AccountEntity(
                    id = accountId.value,
                    label = credential.email,
                    type = type.name,
                    email = credential.email,
                    encryptedCredential = encryptedCredentialResult.value,
                    isConnected = true,
                    lastRefreshedAtEpochMillis = null,
                )
                AccountId(localAccounts.reconnect(accountToWrite).id)
            }
        }
    }

    private suspend fun prepareCredentialEncryptionKey(): AppResult<Unit> {
        val localCredentialExistsResult = runSuspendAsAppResult(::mapAccountStorageError) {
            localAccounts.all().isNotEmpty()
        }
        return when (localCredentialExistsResult) {
            is AppResult.Failure -> localCredentialExistsResult
            is AppResult.Success -> if (localCredentialExistsResult.value) {
                AppResult.Success(Unit)
            } else {
                dataEncryption.createKeyIfMissing(EncryptionKey.ACCOUNT_CREDENTIAL)
            }
        }
    }

    private fun createStableAccountId(type: AccountType, email: String): String = UUID.nameUUIDFromBytes(
        "${type.name}|${email.lowercase()}".toByteArray(StandardCharsets.UTF_8),
    ).toString()
}

internal fun mapAccountStorageError(throwable: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Account storage operation failed",
    cause = throwable,
)
