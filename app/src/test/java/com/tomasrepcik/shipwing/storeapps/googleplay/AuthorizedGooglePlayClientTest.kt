package com.tomasrepcik.shipwing.storeapps.googleplay

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.google.AccessTokenProvider
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.TestFixtures
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class AuthorizedGooglePlayClientTest {
    @Test
    fun `Given a rejected token when the user retries then a new token is used`() = runTest {
        // GIVEN
        val tokens = FakeAccessTokens()
        val client = AuthorizedGooglePlayClient(tokens)
        val headers = mutableListOf<String>()

        // WHEN
        val firstResult = client.execute(TestFixtures.accountId, "fetch apps") { header ->
            headers += header
            throw HttpException(Response.error<Unit>(401, "".toResponseBody()))
        }

        // THEN
        assertEquals(AppErrorCode.UNAUTHORIZED, (firstResult as AppResult.Failure).error.code)
        assertEquals(listOf("Bearer rejected-token"), headers)
        assertEquals(listOf("rejected-token"), tokens.clearedTokens)

        // WHEN
        val retryResult = client.execute(TestFixtures.accountId, "fetch apps") { header ->
            headers += header
            "apps"
        }

        // THEN
        assertEquals(AppResult.Success("apps"), retryResult)
        assertEquals(listOf("Bearer rejected-token", "Bearer fresh-token"), headers)
    }

    @Test
    fun `Given forbidden access when fetching apps then the token is retained`() = runTest {
        // GIVEN
        val tokens = FakeAccessTokens()
        val client = AuthorizedGooglePlayClient(tokens)

        // WHEN
        val result = client.execute(TestFixtures.accountId, "fetch apps") {
            throw HttpException(Response.error<Unit>(403, "".toResponseBody()))
        }

        // THEN
        assertEquals(AppErrorCode.FORBIDDEN, (result as AppResult.Failure).error.code)
        assertEquals(emptyList<String>(), tokens.clearedTokens)
    }

    @Test
    fun `Given token clearing fails when access is rejected then the original failure is preserved`() = runTest {
        // GIVEN
        val tokens = FakeAccessTokens(AppResult.Failure(AppError(AppErrorCode.NETWORK, "clear failed")))
        val client = AuthorizedGooglePlayClient(tokens)

        // WHEN
        val result = client.execute(TestFixtures.accountId, "fetch apps") {
            throw HttpException(Response.error<Unit>(401, "".toResponseBody()))
        }

        // THEN
        assertEquals(AppErrorCode.UNAUTHORIZED, (result as AppResult.Failure).error.code)
    }

    private class FakeAccessTokens(
        val clearResult: AppResult<Unit> = AppResult.Success(Unit),
    ) : AccessTokenProvider {
        val clearedTokens = mutableListOf<String>()

        override suspend fun loadAccessToken(accountId: AccountId): AppResult<String> =
            AppResult.Success(if (clearedTokens.isEmpty()) "rejected-token" else "fresh-token")

        override suspend fun clearAccessToken(accountId: AccountId, accessToken: String): AppResult<Unit> {
            clearedTokens += accessToken
            return clearResult
        }
    }
}
