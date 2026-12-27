package com.tomasrepcik.shipwing.accounts.google

import com.tomasrepcik.shipwing.testing.TestClock
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.FakeAccountRepository
import com.tomasrepcik.shipwing.testing.FakeGoogleAuthorizationRepository
import com.tomasrepcik.shipwing.testing.TestFixtures
import java.security.KeyPairGenerator
import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GoogleAccessTokenProviderTest {
    @Test
    fun `Given a Google account when a token is requested then the authorization repository refreshes it`() = runTest {
        // GIVEN
        val localAccounts = FakeAccountRepository(
            credentialResult = AppResult.Success(TestFixtures.googleCredential()),
        )
        val googleAuthorization = FakeGoogleAuthorizationRepository()
        val accessTokens = GoogleAccessTokenProvider(
            localAccounts,
            UnusedGoogleTokenService,
            googleAuthorization,
            TestClock(),
        )

        // WHEN
        val accessTokenResult = accessTokens.loadAccessToken(TestFixtures.accountId)

        // THEN
        assertEquals(AppResult.Success("refreshed-access-token"), accessTokenResult)
        assertEquals(listOf("qa@example.com"), googleAuthorization.refreshedEmails)
    }

    @Test
    fun `Given a rejected Google token when cleared then the next token request uses Google authorization`() = runTest {
        // GIVEN
        val localAccounts = FakeAccountRepository(
            credentialResult = AppResult.Success(TestFixtures.googleCredential()),
        )
        val googleAuthorization = FakeGoogleAuthorizationRepository()
        val accessTokens = GoogleAccessTokenProvider(
            localAccounts,
            UnusedGoogleTokenService,
            googleAuthorization,
            TestClock(),
        )

        // WHEN
        val clearResult = accessTokens.clearAccessToken(TestFixtures.accountId, "rejected-token")
        val tokenResult = accessTokens.loadAccessToken(TestFixtures.accountId)

        // THEN
        assertEquals(AppResult.Success(Unit), clearResult)
        assertEquals(listOf("rejected-token"), googleAuthorization.clearedTokens)
        assertEquals(AppResult.Success("refreshed-access-token"), tokenResult)
    }

    @Test
    fun `Given a service account when requesting a token then the assertion declares RS256`() = runTest {
        // GIVEN
        val privateKey = KeyPairGenerator.getInstance("RSA").generateKeyPair().private
        val encoded = Base64.getMimeEncoder().encodeToString(privateKey.encoded)
        val credential = TestFixtures.serviceAccountCredential().copy(
            privateKeyPem = """
                -----BEGIN PRIVATE KEY-----
                $encoded
                -----END PRIVATE KEY-----
            """.trimIndent(),
        )
        val accounts = FakeAccountRepository(credentialResult = AppResult.Success(credential))
        val tokens = FakeTokenService()
        val sut = GoogleAccessTokenProvider(accounts, tokens, FakeGoogleAuthorizationRepository(), TestClock())

        // WHEN
        val result = sut.loadAccessToken(TestFixtures.accountId)

        // THEN
        assertEquals(AppResult.Success("service-token"), result)
        val header = Base64.getUrlDecoder().decode(tokens.assertion.substringBefore('.')).decodeToString()
        val fields = Json.parseToJsonElement(header).jsonObject
        assertEquals("RS256", fields["alg"]?.jsonPrimitive?.content)
        assertEquals("JWT", fields["typ"]?.jsonPrimitive?.content)
    }

    private class FakeTokenService : GoogleTokenService {
        lateinit var assertion: String

        override suspend fun exchangeServiceAccountToken(
            tokenUrl: String,
            grantType: String,
            assertion: String,
        ): TokenResponse {
            this.assertion = assertion
            return TokenResponse("service-token", 3600, "Bearer")
        }
    }

    private data object UnusedGoogleTokenService : GoogleTokenService {
        override suspend fun exchangeServiceAccountToken(
            tokenUrl: String,
            grantType: String,
            assertion: String,
        ): TokenResponse = error("Not used")
    }
}
