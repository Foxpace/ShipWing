package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.test.DataFixtures
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class DownloadableApkSetSelectorTest {
    private lateinit var selector: DownloadableApkSetSelector

    @Before
    fun setUp() {
        selector = DownloadableApkSetSelector(DataFixtures.deviceProfile())
    }

    @Test
    fun `Given Google Play returns no signing key when the APK set is selected then the build is unavailable`() {
        // GIVEN
        val googlePlayApks = GooglePlayApksResponse()

        // WHEN
        val downloadableApkSetResult = select(googlePlayApks)

        // THEN
        assertFailure(
            downloadableApkSetResult,
            AppErrorCode.NOT_FOUND,
            DownloadableApkSetUnavailableReason.NO_APKS,
        )
    }

    @Test
    fun `Given an asset delivery build when its APK set is selected then unsupported delivery is reported`() {
        // GIVEN
        val googlePlayApks = DataFixtures.googlePlayApksResponse(
            universalApk = DataFixtures.googlePlayApk("universal"),
            assetPackSlices = listOf(GooglePlayAssetPackSliceDto("asset", "assets", "slice")),
        )

        // WHEN
        val downloadableApkSetResult = select(googlePlayApks)

        // THEN
        assertFailure(
            downloadableApkSetResult,
            AppErrorCode.VALIDATION,
            DownloadableApkSetUnavailableReason.ASSET_DELIVERY,
        )
    }

    @Test
    fun `Given compatible splits when selected then the highest compatible variant is returned`() {
        // GIVEN
        val googlePlayApks = DataFixtures.googlePlayApksResponse(
            splitApks = listOf(
                DataFixtures.googlePlayApk("old-base", variant = 1),
                DataFixtures.googlePlayApk("new-base", variant = 2),
                DataFixtures.googlePlayApk("new-config", variant = 2),
            ),
            variants = listOf(
                DataFixtures.googlePlayVariant(1, minimumSdk = 21),
                DataFixtures.googlePlayVariant(2, minimumSdk = 34),
            ),
            certificate = "certificate",
        )

        // WHEN
        val downloadableApkSetResult = select(googlePlayApks) as AppResult.Success

        // THEN
        assertEquals("certificate", downloadableApkSetResult.value.certificateSha256Hash)
        assertEquals(
            listOf(downloadUrl("new-base"), downloadUrl("new-config")),
            downloadableApkSetResult.value.downloadUrls,
        )
    }

    @Test
    fun `Given no split or standalone APK when the APK set is selected then a universal APK is returned`() {
        // GIVEN
        val googlePlayApks = DataFixtures.googlePlayApksResponse(
            universalApk = DataFixtures.googlePlayApk("universal"),
        )

        // WHEN
        val downloadableApkSetResult = select(googlePlayApks) as AppResult.Success

        // THEN
        assertEquals(listOf(downloadUrl("universal")), downloadableApkSetResult.value.downloadUrls)
    }

    @Test
    fun `Given a dynamic feature APK when the APK set is selected then unsupported delivery is reported`() {
        // GIVEN
        val googlePlayApks = DataFixtures.googlePlayApksResponse(
            universalApk = DataFixtures.googlePlayApk("feature", module = "payments"),
        )

        // WHEN
        val downloadableApkSetResult = select(googlePlayApks)

        // THEN
        assertFailure(
            downloadableApkSetResult,
            AppErrorCode.VALIDATION,
            DownloadableApkSetUnavailableReason.DYNAMIC_FEATURE,
        )
    }

    private fun assertFailure(
        downloadableApkSetResult: AppResult<DownloadableApkSet>,
        code: AppErrorCode,
        reason: DownloadableApkSetUnavailableReason,
    ) {
        val unavailableApkSetResult = downloadableApkSetResult as AppResult.Failure
        assertEquals(code, unavailableApkSetResult.error.code)
        assertEquals(
            reason.name,
            unavailableApkSetResult.error
                .context[DownloadableApkSetSelector.APK_SET_UNAVAILABLE_REASON_CONTEXT],
        )
    }

    private fun select(googlePlayApks: GooglePlayApksResponse): AppResult<DownloadableApkSet> =
        selector.selectForDevice(googlePlayApks, DataFixtures.packageName, DataFixtures.versionCode)

    private fun downloadUrl(downloadId: String) =
        "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${DataFixtures.packageName}/" +
            "generatedApks/${DataFixtures.versionCode}/downloads/$downloadId:download"
}
