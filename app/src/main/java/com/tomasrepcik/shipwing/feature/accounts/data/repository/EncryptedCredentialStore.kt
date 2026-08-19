package com.tomasrepcik.shipwing.feature.accounts.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.core.security.KeystoreCipher
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import java.nio.charset.StandardCharsets
import java.util.UUID

internal class EncryptedCredentialStore(
    private val dao: AccountDao,
    private val cipher: KeystoreCipher,
) {
    fun decodeServiceAccount(encoded: String): AppResult<AccountCredential.ServiceAccount> =
        decode(encoded).flatMap { credential ->
            if (credential is AccountCredential.ServiceAccount) {
                AppResult.Success(credential)
            } else {
                AppResult.Failure(credentialValidationError("Credential type must be service_account"))
            }
        }

    fun googleCredential(email: String, accessToken: String): AppResult<AccountCredential.GoogleOAuth> =
        runCatching { AccountCredential.GoogleOAuth(email, accessToken).validated() }
            .fold(
                onSuccess = { AppResult.Success(it as AccountCredential.GoogleOAuth) },
                onFailure = { AppResult.Failure(credentialValidationError(it.message.orEmpty(), it)) },
            )

    suspend fun persist(type: AccountType, credential: AccountCredential): AppResult<AccountId> {
        val existing = dao.accountByIdentity(type.name, credential.email)
        val accountId = AccountId(existing?.id ?: stableAccountId(type, credential.email))
        return when (
            val encrypted = cipher.encrypt(
                KeystoreCipher.CREDENTIAL_ALIAS,
                credential.encode().toByteArray(StandardCharsets.UTF_8),
                KeystoreCipher.aad(accountId.value),
            )
        ) {
            is AppResult.Failure -> encrypted
            is AppResult.Success -> suspendAppResultOf(::accountStorageError) {
                val candidate = AccountEntity(
                    id = accountId.value,
                    label = credential.email,
                    type = type.name,
                    email = credential.email,
                    credentialEnvelope = encrypted.value,
                    isConnected = true,
                    lastSyncedAtEpochMillis = null,
                )
                AccountId(dao.reconnect(candidate).id)
            }
        }
    }

    fun decrypt(entity: AccountEntity?, accountId: AccountId): AppResult<AccountCredential> {
        if (entity == null) {
            return AppResult.Failure(AppError(AppErrorCode.NOT_FOUND, "Account credential does not exist"))
        }
        return when (
            val decrypted = cipher.decrypt(
                KeystoreCipher.CREDENTIAL_ALIAS,
                entity.credentialEnvelope,
                KeystoreCipher.aad(accountId.value),
            )
        ) {
            is AppResult.Failure -> decrypted
            is AppResult.Success -> decode(decrypted.value)
        }
    }

    private fun decode(bytes: ByteArray): AppResult<AccountCredential> =
        decode(String(bytes, StandardCharsets.UTF_8)).also { bytes.fill(0) }

    private fun decode(encoded: String): AppResult<AccountCredential> = runCatching {
        AccountCredential.decode(encoded)
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Failure(credentialValidationError(it.message.orEmpty(), it)) },
    )

    private fun stableAccountId(type: AccountType, email: String): String = UUID.nameUUIDFromBytes(
        "${type.name}|${email.lowercase()}".toByteArray(StandardCharsets.UTF_8),
    ).toString()
}

private inline fun <T, R> AppResult<T>.flatMap(transform: (T) -> AppResult<R>): AppResult<R> = when (this) {
    is AppResult.Success -> transform(value)
    is AppResult.Failure -> this
}

private fun credentialValidationError(message: String, cause: Throwable? = null) = AppError(
    code = AppErrorCode.VALIDATION,
    diagnosticMessage = "Credential JSON failed structural validation: $message",
    cause = cause,
)

internal fun accountStorageError(throwable: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Account storage operation failed",
    cause = throwable,
)
