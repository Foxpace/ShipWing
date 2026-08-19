package com.tomasrepcik.shipwing.feature.accounts.data.remote

import android.accounts.Account
import android.content.Context
import android.util.Base64
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.Scopes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.common.api.ApiException
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.network.toNetworkError
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

interface AccessTokenProvider {
    suspend fun token(accountId: AccountId): AppResult<String>
}

class GoogleAccessTokenProvider(
    context: Context,
    private val accounts: AccountRepository,
    private val service: GoogleTokenService,
    private val clock: Clock = Clock.systemUTC(),
) : AccessTokenProvider {
    private val authorizationClient = Identity.getAuthorizationClient(context.applicationContext)

    override suspend fun token(accountId: AccountId): AppResult<String> =
        when (val result = accounts.credential(accountId)) {
            is AppResult.Success -> token(result.value)
            is AppResult.Failure -> result
        }

    private suspend fun token(credential: AccountCredential): AppResult<String> = when (credential) {
        is AccountCredential.ServiceAccount -> serviceAccountToken(credential)
        is AccountCredential.GoogleOAuth -> googleToken(credential)
    }

    private suspend fun serviceAccountToken(credential: AccountCredential.ServiceAccount): AppResult<String> =
        suspendAppResultOf({ throwable -> throwable.toNetworkError("service account authorization") }) {
            service.serviceAccountToken(
                tokenUrl = credential.tokenUri,
                grantType = JWT_GRANT,
                assertion = createAssertion(credential),
            ).accessToken
        }

    private suspend fun googleToken(credential: AccountCredential.GoogleOAuth): AppResult<String> {
        val request = AuthorizationRequest.builder()
            .setAccount(Account(credential.email, GOOGLE_ACCOUNT_TYPE))
            .setRequestedScopes(REQUESTED_SCOPES)
            .build()
        val authorization = try {
            authorizationClient.authorize(request).await()
        } catch (exception: CancellationException) {
            throw exception
        } catch (throwable: ApiException) {
            return AppResult.Failure(throwable.toNetworkError("Google account authorization"))
        }
        if (authorization.hasResolution()) {
            return AppResult.Failure(
                AppError(
                    code = AppErrorCode.UNAUTHORIZED,
                    diagnosticMessage = "Google authorization requires foreground user consent",
                    context = mapOf("reauthorizationRequired" to "true"),
                ),
            )
        }
        val accessToken = authorization.accessToken
        return if (accessToken.isNullOrBlank()) {
            AppResult.Failure(
                AppError(AppErrorCode.UNAUTHORIZED, "Google authorization returned no access token"),
            )
        } else {
            AppResult.Success(accessToken)
        }
    }

    private fun createAssertion(credential: AccountCredential.ServiceAccount): String {
        val now = clock.instant().epochSecond
        val header = Json.encodeToString(ServiceAccountJwtHeader()).encoded()
        val claims = Json.encodeToString(
            ServiceAccountJwtClaims(
                issuer = credential.email,
                scope = SCOPES,
                audience = credential.tokenUri,
                issuedAt = now,
                expiresAt = now + ASSERTION_LIFETIME_SECONDS,
            ),
        ).encoded()
        val unsigned = "$header.$claims"
        val signature = Signature.getInstance("SHA256withRSA")
        signature.initSign(privateKey(credential.privateKeyPem))
        signature.update(unsigned.toByteArray(StandardCharsets.UTF_8))
        return "$unsigned.${signature.sign().encoded()}"
    }

    private fun privateKey(pem: String) = KeyFactory.getInstance("RSA").generatePrivate(
        PKCS8EncodedKeySpec(
            Base64.decode(
                pem.replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replace("\n", ""),
                Base64.DEFAULT,
            ),
        ),
    )

    private fun String.encoded(): String = Base64.encodeToString(
        toByteArray(StandardCharsets.UTF_8),
        Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
    )

    private fun ByteArray.encoded(): String = Base64.encodeToString(
        this,
        Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
    )

    companion object {
        private const val JWT_GRANT = "urn:ietf:params:oauth:grant-type:jwt-bearer"
        private const val ASSERTION_LIFETIME_SECONDS = 3600L
        private const val GOOGLE_ACCOUNT_TYPE = "com.google"
        private const val SCOPES = "https://www.googleapis.com/auth/androidpublisher " +
            "https://www.googleapis.com/auth/playdeveloperreporting"
        private val REQUESTED_SCOPES = listOf(
            Scope("https://www.googleapis.com/auth/androidpublisher"),
            Scope("https://www.googleapis.com/auth/playdeveloperreporting"),
            Scope(Scopes.EMAIL),
        )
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
