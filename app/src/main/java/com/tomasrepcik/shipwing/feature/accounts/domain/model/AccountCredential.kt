package com.tomasrepcik.shipwing.feature.accounts.domain.model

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

    fun validated(): AccountCredential = apply {
        require(email.isNotBlank()) { "Credential email is blank" }
        when (this) {
            is GoogleOAuth -> require(accessToken.isNotBlank()) { "OAuth access token is blank" }
            is ServiceAccount -> {
                require(projectId.isNotBlank()) { "Service-account project ID is blank" }
                require(privateKeyPem.isNotBlank()) { "Service-account private key is blank" }
                val endpoint = URI(tokenUri)
                require(endpoint.scheme == HTTPS_SCHEME && endpoint.host == GOOGLE_TOKEN_HOST) {
                    "Credential token URI must use the Google OAuth endpoint"
                }
            }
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

        fun decode(value: String): AccountCredential =
            codec.decodeFromString(serializer(), value).validated()
    }
}
