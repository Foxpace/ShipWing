package com.tomasrepcik.shipwing.feature.accounts.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.appResultOf
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.core.security.KeystoreCipher
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import com.tomasrepcik.shipwing.feature.accounts.data.mapper.toDomain
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import java.nio.charset.StandardCharsets
import java.net.URI
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONException

@Suppress("TooManyFunctions")
class EncryptedAccountRepository(
    private val dao: AccountDao,
    private val cipher: KeystoreCipher,
    private val dispatchers: DispatchersProvider,
) : AccountRepository {
    private val credentialSaveMutex = Mutex()

    override fun observeAccounts(): Flow<AppResult<List<AccountProfile>>> = dao.observeAll()
        .map<List<AccountEntity>, AppResult<List<AccountProfile>>> { accounts ->
            AppResult.Success(accounts.map(AccountEntity::toDomain))
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(AppResult.Failure(storageError("Unable to observe accounts", throwable)))
        }

    override suspend fun accounts(): AppResult<List<AccountProfile>> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageErrorForThrowable) { dao.all().map(AccountEntity::toDomain) }
    }

    override suspend fun importServiceAccount(json: String): AppResult<AccountId> = withContext(dispatchers.io) {
        val validation = appResultOf(::validationError) {
            val parsed = JSONObject(json)
            require(parsed.optString(TYPE_FIELD) == SERVICE_ACCOUNT_TYPE) { "Credential type must be service_account" }
            val email = parsed.required(CLIENT_EMAIL_FIELD)
            parsed.required(PRIVATE_KEY_FIELD)
            parsed.required(PROJECT_ID_FIELD)
            val tokenUri = URI(parsed.required(TOKEN_URI_FIELD))
            require(tokenUri.scheme == HTTPS_SCHEME && tokenUri.host == GOOGLE_TOKEN_HOST) {
                "Credential token URI must use the Google OAuth endpoint"
            }
            email
        }
        when (validation) {
            is AppResult.Success -> suspendAppResultOf(::storageErrorForThrowable) {
                saveCredential(AccountType.SERVICE_ACCOUNT, validation.value, json)
            }
            is AppResult.Failure -> validation
        }
    }

    override suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId> =
        withContext(dispatchers.io) {
            if (email.isBlank() || accessToken.isBlank()) {
                AppResult.Failure(validationError(IllegalArgumentException("OAuth account fields are blank")))
            } else {
                val credential = JSONObject()
                    .put(TYPE_FIELD, GOOGLE_OAUTH_TYPE)
                    .put(CLIENT_EMAIL_FIELD, email)
                    .put(ACCESS_TOKEN_FIELD, accessToken)
                    .toString()
                suspendAppResultOf(::storageErrorForThrowable) {
                    saveCredential(AccountType.GOOGLE, email, credential)
                }
            }
        }

    override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> =
        withContext(dispatchers.io) {
            when (val entity = suspendAppResultOf(::storageErrorForThrowable) { dao.account(accountId.value) }) {
                is AppResult.Success -> decryptCredential(entity.value, accountId)
                is AppResult.Failure -> entity
            }
        }

    override suspend fun updateLabel(accountId: AccountId, label: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            if (label.isBlank()) {
                AppResult.Failure(validationError(IllegalArgumentException("Account label is blank")))
            } else {
                suspendAppResultOf(::storageErrorForThrowable) { dao.updateLabel(accountId.value, label.trim()) }
            }
        }

    override suspend fun disconnect(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageErrorForThrowable) { dao.disconnect(accountId.value) }
    }

    override suspend fun markSynced(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageErrorForThrowable) {
            dao.markSynced(accountId.value, System.currentTimeMillis())
        }
    }

    override suspend fun remove(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageErrorForThrowable) { dao.delete(accountId.value) }
    }

    private suspend fun saveCredential(type: AccountType, email: String, plaintext: String): AccountId =
        credentialSaveMutex.withLock {
            val existing = dao.accountByIdentity(type.name, email)
            val id = AccountId(existing?.id ?: UUID.randomUUID().toString())
            val encrypted = cipher.encrypt(
                KeystoreCipher.CREDENTIAL_ALIAS,
                plaintext.toByteArray(StandardCharsets.UTF_8),
                KeystoreCipher.aad(id.value),
            )
            val envelope = when (encrypted) {
                is AppResult.Success -> encrypted.value
                is AppResult.Failure -> throw SecureStorageException(
                    encrypted.error.diagnosticMessage,
                    encrypted.error.cause,
                )
            }
            val updated = refreshedAccountEntity(existing, type, email, envelope, id.value)
            dao.upsert(updated)
            AccountId(updated.id)
        }

    private fun decryptCredential(entity: AccountEntity?, accountId: AccountId): AppResult<AccountCredential> {
        if (entity == null) {
            return AppResult.Failure(
                AppError(AppErrorCode.NOT_FOUND, "Account credential does not exist"),
            )
        }
        return when (
            val decrypted = cipher.decrypt(
                KeystoreCipher.CREDENTIAL_ALIAS,
                entity.credentialEnvelope,
                KeystoreCipher.aad(accountId.value),
            )
        ) {
            is AppResult.Success -> parseCredential(decrypted.value)
            is AppResult.Failure -> decrypted
        }
    }

    private fun parseCredential(bytes: ByteArray): AppResult<AccountCredential> = try {
        val json = JSONObject(String(bytes, StandardCharsets.UTF_8))
        val credential = when (json.required(TYPE_FIELD)) {
            SERVICE_ACCOUNT_TYPE -> AccountCredential.ServiceAccount(
                email = json.required(CLIENT_EMAIL_FIELD),
                projectId = json.required(PROJECT_ID_FIELD),
                privateKeyPem = json.required(PRIVATE_KEY_FIELD),
                tokenUri = json.required(TOKEN_URI_FIELD),
            )
            GOOGLE_OAUTH_TYPE -> AccountCredential.GoogleOAuth(
                email = json.required(CLIENT_EMAIL_FIELD),
                accessToken = json.required(ACCESS_TOKEN_FIELD),
            )
            else -> return AppResult.Failure(
                AppError(AppErrorCode.VALIDATION, "Unsupported credential type"),
            )
        }
        AppResult.Success(credential)
    } catch (exception: IllegalArgumentException) {
        AppResult.Failure(validationError(exception))
    } catch (exception: JSONException) {
        AppResult.Failure(validationError(exception))
    } finally {
        bytes.fill(0)
    }

    private fun JSONObject.required(key: String): String = getString(key).also { value ->
        require(value.isNotBlank()) { "Required credential field is blank: $key" }
    }

    private fun validationError(throwable: Throwable) = AppError(
        code = AppErrorCode.VALIDATION,
        diagnosticMessage = "Credential JSON failed structural validation",
        cause = throwable,
    )

    private fun storageErrorForThrowable(throwable: Throwable) = storageError(
        "Account storage operation failed",
        throwable,
    )

    private fun storageError(message: String, throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = message,
        cause = throwable,
    )

    private class SecureStorageException(message: String, cause: Throwable?) : IllegalStateException(message, cause)

    companion object {
        private const val TYPE_FIELD = "type"
        private const val CLIENT_EMAIL_FIELD = "client_email"
        private const val PRIVATE_KEY_FIELD = "private_key"
        private const val PROJECT_ID_FIELD = "project_id"
        private const val TOKEN_URI_FIELD = "token_uri"
        private const val ACCESS_TOKEN_FIELD = "access_token"
        private const val SERVICE_ACCOUNT_TYPE = "service_account"
        private const val GOOGLE_OAUTH_TYPE = "google_oauth"
        private const val HTTPS_SCHEME = "https"
        private const val GOOGLE_TOKEN_HOST = "oauth2.googleapis.com"
    }
}

internal fun refreshedAccountEntity(
    existing: AccountEntity?,
    type: AccountType,
    email: String,
    credentialEnvelope: String,
    newId: String,
): AccountEntity = AccountEntity(
    id = existing?.id ?: newId,
    label = existing?.label ?: email,
    type = type.name,
    email = email,
    credentialEnvelope = credentialEnvelope,
    isConnected = true,
    lastSyncedAtEpochMillis = existing?.lastSyncedAtEpochMillis,
)
