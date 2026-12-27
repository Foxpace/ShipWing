package com.tomasrepcik.shipwing.storeapps.googleplay

import com.google.gson.Gson
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.google.AccessTokenProvider
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.DataFixtures
import com.tomasrepcik.shipwing.testing.TestFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GooglePlayStoreAppRemoteDataSourceTest {
    @Test
    fun `Given a track omits serving releases when refreshing then other tracks and the app remain`() = runTest {
        // GIVEN
        val source = sourceWithReleaseJson("""
            {"tracks":[
              {"displayName":"internal","type":"internalTesting"},
              {"displayName":"production","type":"production","servingReleases":[{"versionCodes":["42"]}]}
            ]}
        """.trimIndent())

        // WHEN
        val refreshed = source.fetchStoreApps(TestFixtures.accountId)

        // THEN
        assertTrue(refreshed is AppResult.Success)
        val remoteApps = (refreshed as AppResult.Success).value
        assertEquals(1, remoteApps.storeAppPackages.size)
        assertEquals(listOf(42L), remoteApps.storeAppBuilds.map { it.versionCode })
    }

    @Test
    fun `Given null or absent release arrays when refreshing then the app has no builds`() = runTest {
        for (json in listOf(
            "{}",
            """{"tracks":null}""",
            """{"tracks":[{"displayName":"internal","type":"internalTesting","servingReleases":null}]}""",
            """{"tracks":[{
                "displayName":"internal","type":"internalTesting","servingReleases":[{"versionCodes":null}]
            }]}""",
        )) {
            // GIVEN
            val source = sourceWithReleaseJson(json)

            // WHEN
            val refreshed = source.fetchStoreApps(TestFixtures.accountId)

            // THEN
            assertTrue(refreshed is AppResult.Success)
            val remoteApps = (refreshed as AppResult.Success).value
            assertEquals(1, remoteApps.storeAppPackages.size)
            assertTrue(remoteApps.storeAppBuilds.isEmpty())
        }
    }

    private fun sourceWithReleaseJson(json: String) = GooglePlayStoreAppRemoteDataSource(
        AuthorizedGooglePlayClient(FakeAccessTokens),
        FakePlayReportingService(json),
        UnusedPublisherService,
        DownloadableApkSetSelector(DataFixtures.deviceProfile()),
    )

    private class FakePlayReportingService(private val releaseJson: String) : PlayReportingService {
        override suspend fun searchApplications(
            authorization: String,
            pageSize: Int,
            pageToken: String?,
        ) = ReportingAppsResponse(listOf(ReportingApp("com.example.app")))

        override suspend fun fetchReleaseFilterOptions(
            packageName: String, authorization: String,
        ): ReleaseFilterOptionsResponse =
            Gson().fromJson(releaseJson, ReleaseFilterOptionsResponse::class.java)
    }

    private object FakeAccessTokens : AccessTokenProvider {
        override suspend fun loadAccessToken(accountId: AccountId) = AppResult.Success("token")
        override suspend fun clearAccessToken(accountId: AccountId, accessToken: String) = AppResult.Success(Unit)
    }

    private object UnusedPublisherService : AndroidPublisherService {
        override suspend fun fetchDownloadableApks(
            packageName: String,
            versionCode: Long,
            authorization: String,
            fields: String?,
        ): retrofit2.Response<GooglePlayApksResponse> = error("Not used")
    }
}
