package com.tomasrepcik.shipwing.feature.accounts.data.remote

import android.util.Base64
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.network.toNetworkError
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Clock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

interface AccessTokenProvider {
    suspend fun loadAccessToken(accountId: AccountId): AppResult<String>
}

class GoogleAccessTokenProvider(
    private val localAccounts: AccountRepository,
    private val remoteTokenService: GoogleTokenService,
    private val googleAuthorizationRepository: GoogleAuthorizationRepository,
    private val clock: Clock,
) : AccessTokenProvider {
    override suspend fun loadAccessToken(accountId: AccountId): AppResult<String> =
        when (val localCredentialResult = localAccounts.credential(accountId)) {
            is AppResult.Success -> loadAccessToken(localCredentialResult.value)
            is AppResult.Failure -> localCredentialResult
        }

    private suspend fun loadAccessToken(credential: AccountCredential): AppResult<String> = when (credential) {
        is AccountCredential.ServiceAccount -> loadServiceAccountToken(credential)
        is AccountCredential.GoogleOAuth -> googleAuthorizationRepository.refreshAccessToken(credential.email)
    }

    private suspend fun loadServiceAccountToken(credential: AccountCredential.ServiceAccount): AppResult<String> =
        runSuspendAsAppResult({ throwable -> throwable.toNetworkError("service account authorization") }) {
            remoteTokenService.exchangeServiceAccountToken(
                tokenUrl = credential.tokenUri,
                grantType = JWT_GRANT,
                assertion = createAssertion(credential),
            ).accessToken
        }

    private fun createAssertion(credential: AccountCredential.ServiceAccount): String {
        val now = clock.instant().epochSecond
        val header = Json.encodeToString(ServiceAccountJwtHeader()).encodeBase64()
        val claims = Json.encodeToString(
            ServiceAccountJwtClaims(
                issuer = credential.email,
                scope = SCOPES,
                audience = credential.tokenUri,
                issuedAt = now,
                expiresAt = now + ASSERTION_LIFETIME_SECONDS,
            ),
        ).encodeBase64()

        val unsigned = "$header.$claims"
        val signature = Signature.getInstance("SHA256withRSA")
        signature.initSign(decodePrivateKey(credential.privateKeyPem))
        signature.update(unsigned.toByteArray(StandardCharsets.UTF_8))

        return "$unsigned.${signature.sign().encodeBase64()}"
    }

    private fun decodePrivateKey(pem: String) = KeyFactory.getInstance("RSA").generatePrivate(
        PKCS8EncodedKeySpec(
            Base64.decode(
                pem.replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replace("\n", ""),
                Base64.DEFAULT,
            ),
        ),
    )

    private fun String.encodeBase64(): String = Base64.encodeToString(
        toByteArray(StandardCharsets.UTF_8),
        Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
    )

    private fun ByteArray.encodeBase64(): String = Base64.encodeToString(
        this,
        Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
    )

    companion object {
        private const val JWT_GRANT = "urn:ietf:params:oauth:grant-type:jwt-bearer"
        private const val ASSERTION_LIFETIME_SECONDS = 3600L
        private const val SCOPES = "https://www.googleapis.com/auth/androidpublisher " +
            "https://www.googleapis.com/auth/playdeveloperreporting"
    }
}

@Serializable
private data class ServiceAccountJwtHeader(
    @SerialName("alg") val algorithm: String = "RS256",
    @SerialName("typ") val type: String = "JWT",
)

@Serializable
private data class ServiceAccountJwtClaims(
    @SerialName("iss") val issuer: String,
    val scope: String,
    @SerialName("aud") val audience: String,
    @SerialName("iat") val issuedAt: Long,
    @SerialName("exp") val expiresAt: Long,
)
