package com.tomasrepcik.shipwing.accounts.google

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.platform.network.toNetworkError
import com.tomasrepcik.shipwing.accounts.AccountCredential
import com.tomasrepcik.shipwing.accounts.AccountRepository
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Clock
import java.util.Base64
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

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

    override suspend fun clearAccessToken(accountId: AccountId, accessToken: String): AppResult<Unit> {
        val localCredentialResult = localAccounts.credential(accountId)
        if (localCredentialResult is AppResult.Failure) return localCredentialResult

        return when ((localCredentialResult as AppResult.Success).value) {
            is AccountCredential.GoogleOAuth -> googleAuthorizationRepository.clearAccessToken(accessToken)
            is AccountCredential.ServiceAccount -> AppResult.Success(Unit)
        }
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
        val header = Json.encodeToString(ServiceAccountJwtHeader(algorithm = "RS256", type = "JWT")).encodeBase64()
        val claims = Json.encodeToString(
            ServiceAccountJwtClaims(
                issuer = credential.email,
                scope = GOOGLE_PLAY_SCOPE_URIS.joinToString(" "),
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
            Base64.getMimeDecoder().decode(
                pem.trim().removePrefix("-----BEGIN PRIVATE KEY-----")
                    .removeSuffix("-----END PRIVATE KEY-----"),
            ),
        ),
    )

    private fun String.encodeBase64(): String = toByteArray(StandardCharsets.UTF_8).encodeBase64()

    private fun ByteArray.encodeBase64(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(this)

    companion object {
        private const val JWT_GRANT = "urn:ietf:params:oauth:grant-type:jwt-bearer"
        private const val ASSERTION_LIFETIME_SECONDS = 3600L
    }
}

@Serializable
private data class ServiceAccountJwtHeader(
    @SerialName("alg") val algorithm: String,
    @SerialName("typ") val type: String,
)

@Serializable
private data class ServiceAccountJwtClaims(
    @SerialName("iss") val issuer: String,
    val scope: String,
    @SerialName("aud") val audience: String,
    @SerialName("iat") val issuedAt: Long,
    @SerialName("exp") val expiresAt: Long,
)
