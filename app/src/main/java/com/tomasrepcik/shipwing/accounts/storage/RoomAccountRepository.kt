package com.tomasrepcik.shipwing.accounts.storage

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.emitFailureOrThrowCancellation
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.accounts.AccountType
import com.tomasrepcik.shipwing.platform.security.DataEncryption
import com.tomasrepcik.shipwing.platform.security.EncryptionKey
import com.tomasrepcik.shipwing.accounts.AccountCredential
import com.tomasrepcik.shipwing.accounts.AccountRepository
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class RoomAccountRepository(
    private val localAccounts: AccountDao,
    private val dataEncryption: DataEncryption,
    private val dispatchers: DispatchersProvider,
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

    override suspend fun saveGoogleAccount(email: String): AppResult<AccountId> =
        withContext(dispatchers.io) {
            when (val parsedCredentialResult = credentialCodec.createGoogle(email)) {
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
                is AppResult.Success -> readCredential(localAccountEntity, decryptedCredentialResult.value)
                is AppResult.Failure -> decryptedCredentialResult
            }
        }

    private suspend fun readCredential(account: AccountEntity, plaintext: ByteArray): AppResult<AccountCredential> {
        val encoded = try {
            plaintext.decodeToString()
        } finally {
            plaintext.fill(0)
        }
        val credential = AccountCredential.decode(encoded)
        val google = (credential as? AppResult.Success)?.value as? AccountCredential.GoogleOAuth ?: return credential
        if (encoded == google.encode()) return credential

        // Rewriting older Google records drops the sign-in token without overwriting a concurrent reconnect.
        return when (val replacement = dataEncryption.encryptCredential(AccountId(account.id), google)) {
            is AppResult.Failure -> replacement
            is AppResult.Success -> runSuspendAsAppResult(::mapAccountStorageError) {
                localAccounts.replaceCredential(account.id, account.encryptedCredential, replacement.value)
                google
            }
        }
    }

    private suspend fun persist(type: AccountType, credential: AccountCredential): AppResult<AccountId> {
        val lookup = runSuspendAsAppResult(::mapAccountStorageError) {
            localAccounts.accountByIdentity(type.name, credential.email)
        }
        if (lookup is AppResult.Failure) return lookup
        val localExistingAccount = (lookup as AppResult.Success).value
        val accountId = AccountId(localExistingAccount?.id ?: createStableAccountId(type, credential.email))
        val keyPreparationResult = prepareCredentialEncryptionKey()
        if (keyPreparationResult is AppResult.Failure) return keyPreparationResult

        return when (val encryptedCredentialResult = dataEncryption.encryptCredential(accountId, credential)) {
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
}

private fun createStableAccountId(type: AccountType, email: String): String = UUID.nameUUIDFromBytes(
    "${type.name}|${email.lowercase()}".toByteArray(StandardCharsets.UTF_8),
).toString()

private fun DataEncryption.encryptCredential(accountId: AccountId, credential: AccountCredential): AppResult<String> {
    val associatedData = DataEncryption.encodeAssociatedData(accountId.value)
    val plaintext = credential.encode().encodeToByteArray()
    return try {
        encrypt(EncryptionKey.ACCOUNT_CREDENTIAL, plaintext, associatedData)
    } finally {
        plaintext.fill(0)
    }
}

internal fun mapAccountStorageError(throwable: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Account storage operation failed",
    cause = throwable,
)
