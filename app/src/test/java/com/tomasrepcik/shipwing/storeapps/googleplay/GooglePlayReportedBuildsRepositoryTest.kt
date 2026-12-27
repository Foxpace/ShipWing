package com.tomasrepcik.shipwing.storeapps.googleplay

import com.google.gson.JsonParser
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.google.AccessTokenProvider
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.TestFixtures
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class GooglePlayReportedBuildsRepositoryTest {
    private val requests = mutableListOf<Request>()
    private val app = TestFixtures.storeAppPackageId
    private val dates = """
        {"freshnessInfo":{"freshnesses":[
          {"aggregationPeriod":"HOURLY","latestEndTime":{"year":2026,"month":9,"day":6,"hours":5}},
          {"aggregationPeriod":"DAILY","latestEndTime":{
            "year":2026,"month":9,"day":5,"timeZone":{"id":"America/Los_Angeles"}
          }}
        ]}}
    """.trimIndent()

    @Test
    fun `Given paged daily reports when reading history then only distinct valid build numbers remain`() = runTest {
        // GIVEN
        val first = """
            {"rows":[{"dimensions":[{"dimension":"versionCode","int64Value":"12"}]},
                     {"dimensions":[{"dimension":"versionCode","int64Value":"0"}]},
                     {"dimensions":[{"dimension":"versionCode","int64Value":"bad"}]},
                     {"dimensions":[{"dimension":"apiLevel","int64Value":"31"}]},{}],"nextPageToken":"more"}
        """.trimIndent()
        val second = """
            {"rows":[{"dimensions":[{"dimension":"versionCode","int64Value":"12"}]},
                     {"dimensions":[{"dimension":"versionCode","stringValue":"5"}]}]}
        """.trimIndent()
        val reports = repository(listOf(dates, first, second))

        // WHEN
        val versions = reports.versionCodes(app)

        // THEN
        assertEquals(AppResult.Success(setOf(12L, 5L)), versions)
        assertEquals(3, requests.size)
        assertEquals("GET", requests.first().method)
        val request = requests[1]
        assertEquals("/v1beta1/apps/${app.packageName}/crashRateMetricSet:query", request.url.encodedPath)
        assertEquals("rows(dimensions),nextPageToken", request.url.queryParameter("fields"))
        assertEquals("Bearer test", request.header("Authorization"))
        val query = request.query()
        val timeline = query.getAsJsonObject("timelineSpec")
        assertEquals("DAILY", timeline["aggregationPeriod"].asString)
        val zone = """{"id":"America/Los_Angeles"}"""
        val start = JsonParser.parseString("""{"year":2026,"month":6,"day":7,"timeZone":$zone}""")
        val end = JsonParser.parseString("""{"year":2026,"month":9,"day":5,"timeZone":$zone}""")
        assertEquals(start, timeline["startTime"])
        assertEquals(end, timeline["endTime"])
        assertEquals("versionCode", query["dimensions"].asJsonArray.single().asString)
        assertEquals("more", requests.last().query()["pageToken"].asString)
    }

    @Test
    fun `Given an app with no report rows when reading history then no numbers are suggested`() = runTest {
        // GIVEN
        val reports = repository(listOf(dates, "{}"))

        // WHEN
        val versions = reports.versionCodes(app)

        // THEN
        assertEquals(AppResult.Success(emptySet<Long>()), versions)
    }

    @Test
    fun `Given no daily report date when reading history then no unsupported query is sent`() = runTest {
        // GIVEN
        val reports = repository(listOf("""{"freshnessInfo":{}}"""))

        // WHEN
        val versions = reports.versionCodes(app)

        // THEN
        assertEquals(AppResult.Success(emptySet<Long>()), versions)
        assertEquals(1, requests.size)
    }

    @Test
    fun `Given an empty response body when loading reports then the failure can be retried`() = runTest {
        // GIVEN
        val reports = repository(listOf("null"))

        // WHEN
        val result = reports.versionCodes(app) as AppResult.Failure

        // THEN
        assertEquals(AppErrorCode.NETWORK, result.error.code)
        assertEquals(true, result.error.isRetryable)
    }

    private fun Request.query() = Buffer().use { buffer ->
        checkNotNull(body).writeTo(buffer)
        JsonParser.parseString(buffer.readUtf8()).asJsonObject
    }

    @Test
    fun `Given a gap in version numbers when checking previous builds then missing APKs are skipped`() = runTest {
        // GIVEN
        val reports = repository(listOf("{}", """{"generatedApks":[{}]}"""))

        // WHEN
        val missing = reports.hasGeneratedApks(app, 41)
        val available = reports.hasGeneratedApks(app, 40)

        // THEN
        assertEquals(AppResult.Success(false), missing)
        assertEquals(AppResult.Success(true), available)
        assertEquals("GET", requests.first().method)
        val path = "/androidpublisher/v3/applications/${app.packageName}/generatedApks/40"
        assertEquals(path, requests.last().url.encodedPath)
    }

    @Test
    fun `Given a missing version when Play returns not found then it is a normal gap`() = runTest {
        // GIVEN
        val reports = repository(listOf("{}"), status = 404)

        // WHEN
        val result = reports.hasGeneratedApks(app, 41)

        // THEN
        assertEquals(AppResult.Success(false), result)
    }

    private fun repository(pages: List<String>, status: Int = 200): GooglePlayReportedBuildsRepository {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val body = pages[requests.size]
            requests += chain.request()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("Test response")
                .body(body.toResponseBody())
                .build()
        }.build()
        val retrofit = Retrofit.Builder()
            .baseUrl("https://playdeveloperreporting.googleapis.com/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        return GooglePlayReportedBuildsRepository(
            AuthorizedGooglePlayClient(FakeTokens),
            retrofit.create(PlayBuildHistoryService::class.java),
            retrofit.create(AndroidPublisherService::class.java),
        )
    }

    private object FakeTokens : AccessTokenProvider {
        override suspend fun loadAccessToken(accountId: AccountId) = AppResult.Success("test")
        override suspend fun clearAccessToken(accountId: AccountId, accessToken: String) = AppResult.Success(Unit)
    }
}
