package com.tomasrepcik.shipwing.platform.network

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.google.AccessTokenProvider
import com.tomasrepcik.shipwing.downloads.transfer.ApkDownloadService
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.map
import com.tomasrepcik.shipwing.platform.toDiagnosticIssue
import com.tomasrepcik.shipwing.storeapps.googleplay.AndroidPublisherService
import com.tomasrepcik.shipwing.storeapps.googleplay.AuthorizedGooglePlayClient
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class GoogleResponseBodyTest {
    @Test
    fun `Given an empty response when looking up APKs then a recoverable error is returned`() = runTest {
        for ((status, body) in listOf(204 to "", 200 to "null")) {
            // GIVEN
            val service = retrofit(status, body).create(AndroidPublisherService::class.java)

            // WHEN
            val result = authorization.executeResult(AccountId("test"), "downloadable APK lookup") { token ->
                service.fetchDownloadableApks("com.example.app", 42L, token)
                    .googleBodyResult("downloadable APK lookup")
            } as AppResult.Failure

            // THEN
            assertEquals(AppErrorCode.NETWORK, result.error.code)
            assertTrue(result.error.isRetryable)
            val details = result.error.toDiagnosticIssue()
            assertEquals("downloadable APK lookup", details.operation)
            assertEquals(status.toString(), details.context["httpStatus"])
            assertEquals("EMPTY_BODY", details.context["responseReason"])
        }
    }

    @Test
    fun `Given no APK body when downloading then the response does not cause a null pointer`() = runTest {
        // GIVEN
        val service = retrofit(204, "").create(ApkDownloadService::class.java)

        // WHEN
        val result = authorization.executeResult(AccountId("test"), "APK download") { token ->
            service.download("https://androidpublisher.googleapis.com/test", token).googleBodyResult("APK download")
        } as AppResult.Failure

        // THEN
        assertEquals("EMPTY_BODY", result.error.context["responseReason"])
        assertEquals("APK download", result.error.toDiagnosticIssue().operation)
    }

    @Test
    fun `Given an unexpected request failure when mapped then diagnostics retain the operation`() {
        // GIVEN
        val failure = KotlinNullPointerException()

        // WHEN
        val details = failure.toNetworkError("APK download").toDiagnosticIssue()

        // THEN
        assertEquals("APK download", details.operation)
        assertEquals("KotlinNullPointerException", details.causeType)
    }

    @Test
    fun `Given a stored APK URL when downloading then media content is requested and returned`() = runTest {
        // GIVEN
        val service = retrofit(200, "APK bytes", requireMedia = true).create(ApkDownloadService::class.java)
        val storedUrl = "https://androidpublisher.googleapis.com/androidpublisher/v3/" +
            "applications/com.example.app/generatedApks/42/downloads/base:download"

        // WHEN
        val result = authorization.executeResult(AccountId("test"), "APK download") { token ->
            service.download(storedUrl, token).googleBodyResult("APK download").map { body -> body.use { it.string() } }
        }

        // THEN
        assertEquals(AppResult.Success("APK bytes"), result)
    }

    private fun retrofit(status: Int, body: String, requireMedia: Boolean = false): Retrofit {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val responseStatus = if (requireMedia && chain.request().url.queryParameter("alt") != "media") {
                204
            } else {
                status
            }
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(responseStatus)
                .message("Test response")
                .body(body.toResponseBody())
                .build()
        }.build()
        return Retrofit.Builder()
            .baseUrl("https://androidpublisher.googleapis.com/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    private val authorization = AuthorizedGooglePlayClient(object : AccessTokenProvider {
        override suspend fun loadAccessToken(accountId: AccountId) = AppResult.Success("test-token")
        override suspend fun clearAccessToken(accountId: AccountId, accessToken: String) = AppResult.Success(Unit)
    })
}
