package com.tomasrepcik.shipwing.feature.accounts.domain.model

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runAsAppResult
import java.net.URI
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
sealed interface AccountCredential {
    val email: String

    @Serializable
    @SerialName(SERVICE_ACCOUNT_TYPE)
    data class ServiceAccount(
        @SerialName("client_email")
        override val email: String,
        @SerialName("project_id")
        val projectId: String,
        @SerialName("private_key")
        val privateKeyPem: String,
        @SerialName("token_uri")
        val tokenUri: String,
    ) : AccountCredential

    @Serializable
    @SerialName(GOOGLE_OAUTH_TYPE)
    data class GoogleOAuth(
        @SerialName("client_email")
        override val email: String,
        @SerialName("access_token")
        val accessToken: String,
    ) : AccountCredential

    fun encode(): String = codec.encodeToString(serializer(), this)

    fun validate(): AppResult<AccountCredential> {
        if (email.isBlank()) return createCredentialValidationFailure("Credential email is blank")
        val credentialError = when (this) {
            is GoogleOAuth -> findValidationError()
            is ServiceAccount -> findValidationError()
        }
        if (credentialError != null) return AppResult.Failure(credentialError)
        return AppResult.Success(this)
    }

    private fun GoogleOAuth.findValidationError(): AppError? {
        if (accessToken.isBlank()) return createCredentialValidationError("OAuth access token is blank")
        return null
    }

    private fun ServiceAccount.findValidationError(): AppError? {
        if (projectId.isBlank()) return createCredentialValidationError("Service-account project ID is blank")
        if (privateKeyPem.isBlank()) return createCredentialValidationError("Service-account private key is blank")
        val tokenEndpoint = runCatching { URI(tokenUri) }.getOrNull()
        return findTokenEndpointValidationError(tokenEndpoint)
    }

    private fun findTokenEndpointValidationError(tokenEndpoint: URI?): AppError? {
        if (tokenEndpoint == null) {
            return createCredentialValidationError("Credential token URI must use the Google OAuth endpoint")
        }
        return if (tokenEndpoint.scheme == HTTPS_SCHEME && tokenEndpoint.host == GOOGLE_TOKEN_HOST) {
            null
        } else {
            createCredentialValidationError("Credential token URI must use the Google OAuth endpoint")
        }
    }

    companion object {
        private const val SERVICE_ACCOUNT_TYPE = "service_account"
        private const val GOOGLE_OAUTH_TYPE = "google_oauth"
        private const val HTTPS_SCHEME = "https"
        private const val GOOGLE_TOKEN_HOST = "oauth2.googleapis.com"
        private val codec = Json {
            classDiscriminator = "type"
            ignoreUnknownKeys = true
        }

        fun decode(value: String): AppResult<AccountCredential> {
            val decodedCredentialResult = runAsAppResult(
                { cause -> createCredentialValidationError(cause.message.orEmpty(), cause) },
            ) {
                codec.decodeFromString(serializer(), value)
            }
            return when (decodedCredentialResult) {
                is AppResult.Success -> decodedCredentialResult.value.validate()
                is AppResult.Failure -> decodedCredentialResult
            }
        }
    }
}

internal fun createCredentialValidationFailure(
    message: String,
    cause: Throwable? = null,
): AppResult.Failure = AppResult.Failure(createCredentialValidationError(message, cause))

private fun createCredentialValidationError(message: String, cause: Throwable? = null) = AppError(
    code = AppErrorCode.VALIDATION,
    diagnosticMessage = "Credential JSON failed structural validation: $message",
    cause = cause,
)
