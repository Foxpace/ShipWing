package com.tomasrepcik.shipwing.feature.accounts.data

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleAccessTokenProvider
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleTokenService
import com.tomasrepcik.shipwing.feature.accounts.data.remote.TokenResponse
import com.tomasrepcik.shipwing.test.FakeAccountRepository
import com.tomasrepcik.shipwing.test.FakeGoogleAuthorizationRepository
import com.tomasrepcik.shipwing.test.TestFixtures
import java.time.Clock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class GoogleAccessTokenProviderTest {
    @Test
    fun `Given a Google account when a token is requested then the authorization repository refreshes it`() = runTest {
        // GIVEN
        val localAccounts = FakeAccountRepository().apply {
            credentialResult = AppResult.Success(TestFixtures.googleCredential())
        }
        val googleAuthorization = FakeGoogleAuthorizationRepository()
        val accessTokens = GoogleAccessTokenProvider(
            localAccounts,
            UnusedGoogleTokenService,
            googleAuthorization,
            Clock.systemUTC(),
        )

        // WHEN
        val accessTokenResult = accessTokens.loadAccessToken(TestFixtures.accountId)

        // THEN
        assertEquals(AppResult.Success("refreshed-access-token"), accessTokenResult)
        assertEquals(listOf("qa@example.com"), googleAuthorization.refreshedEmails)
    }

    private data object UnusedGoogleTokenService : GoogleTokenService {
        override suspend fun exchangeServiceAccountToken(
            tokenUrl: String,
            grantType: String,
            assertion: String,
        ): TokenResponse = error("Not used")
    }
}
