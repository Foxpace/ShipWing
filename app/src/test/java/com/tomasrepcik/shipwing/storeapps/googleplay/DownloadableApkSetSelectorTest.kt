package com.tomasrepcik.shipwing.storeapps.googleplay

import com.google.gson.Gson
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.DataFixtures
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

    @Test
    fun `Given explicit null APK arrays when selected then the universal APK remains downloadable`() {
        // GIVEN
        val response = Gson().fromJson(
            """{"generatedApks":[{
                "generatedSplitApks":null,
                "generatedStandaloneApks":null,
                "generatedAssetPackSlices":null,
                "generatedUniversalApk":{"downloadId":"universal"}
            }]}""",
            GooglePlayApksResponse::class.java,
        )

        // WHEN
        val result = select(response) as AppResult.Success

        // THEN
        assertEquals(listOf(downloadUrl("universal")), result.value.downloadUrls)
    }

    @Test
    fun `Given null signing keys when selected then the build is unavailable`() {
        // GIVEN
        val response = Gson().fromJson("""{"generatedApks":null}""", GooglePlayApksResponse::class.java)

        // WHEN
        val result = select(response)

        // THEN
        assertFailure(result, AppErrorCode.NOT_FOUND, DownloadableApkSetUnavailableReason.NO_APKS)
    }

    @Test
    fun `Given only incompatible variants when selecting then no incompatible fallback is downloaded`() {
        // GIVEN
        val googlePlayApks = DataFixtures.googlePlayApksResponse(
            splitApks = listOf(DataFixtures.googlePlayApk("new-base", variant = 1)),
            variants = listOf(DataFixtures.googlePlayVariant(1, minimumSdk = 99)),
        )

        // WHEN
        val result = select(googlePlayApks)

        // THEN
        assertFailure(result, AppErrorCode.VALIDATION,
            DownloadableApkSetUnavailableReason.NO_COMPATIBLE_VARIANT)
    }

    @Test
    fun `Given both APK sets when installing internally then only compatible unprotected splits are selected`() {
        // GIVEN
        val response = playApksWithProtection()

        // WHEN
        val result = select(response, TrackType.INTERNAL) as AppResult.Success

        // THEN
        assertEquals(listOf(downloadUrl("test-base"), downloadUrl("test-config")), result.value.downloadUrls)
        assertEquals("signing-key", result.value.certificateSha256Hash)
    }

    @Test
    fun `Given both APK sets when installing on another track then only standard splits are selected`() {
        // GIVEN
        val response = playApksWithProtection()
        val tracks = listOf(TrackType.CLOSED, TrackType.OPEN, TrackType.PRODUCTION)

        // WHEN
        val sets = tracks.map { (select(response, it) as AppResult.Success).value }

        // THEN
        sets.forEach { assertEquals(listOf(downloadUrl("standard")), it.downloadUrls) }
    }

    @Test
    fun `Given an unprotected standalone when installing internally then it takes priority over standard splits`() {
        // GIVEN
        val response = Gson().fromJson(
            """{"generatedApks":[{
                "generatedSplitApks":[{"downloadId":"standard"}],
                "unprotectedGeneratedStandaloneApks":[{"downloadId":"test"}]
            }]}""",
            GooglePlayApksResponse::class.java,
        )

        // WHEN
        val result = select(response, TrackType.INTERNAL) as AppResult.Success

        // THEN
        assertEquals(listOf(downloadUrl("test")), result.value.downloadUrls)
    }

    @Test
    fun `Given no compatible unprotected APKs when installing internally then standard APKs remain available`() {
        // GIVEN
        val set = playApksWithProtection().apkSetsBySigningKey.orEmpty().single()
        val incompatible = listOf(DataFixtures.googlePlayApk("incompatible", variant = 99))
        val options = listOf(null, emptyList(), incompatible)

        // WHEN
        val results = options.map { splits ->
            val response = GooglePlayApksResponse(listOf(set.copy(unprotectedSplitApks = splits)))
            (select(response, TrackType.INTERNAL) as AppResult.Success).value
        }

        // THEN
        results.forEach { assertEquals(listOf(downloadUrl("standard")), it.downloadUrls) }
    }

    @Test
    fun `Given incompatible first signing key when selecting then the matching key supplies every APK`() {
        // GIVEN
        val compatible = playApksWithProtection().apkSetsBySigningKey.orEmpty().single()
        val other = compatible.copy(
            certificateSha256Hash = "other-key",
            targetingInfo = TargetingInfoDto(listOf(DataFixtures.googlePlayVariant(2, minimumSdk = 99))),
        )

        // WHEN
        val result = select(GooglePlayApksResponse(listOf(other, compatible))) as AppResult.Success

        // THEN
        assertEquals("signing-key", result.value.certificateSha256Hash)
        assertEquals(listOf(downloadUrl("standard")), result.value.downloadUrls)
    }

    @Test
    fun `Given unsupported internal feature delivery when standard APKs work then use the standard set`() {
        // GIVEN
        val standard = playApksWithProtection().apkSetsBySigningKey.orEmpty().single()
        val feature = DataFixtures.googlePlayApk("payments", variant = 2, module = "payments")
        val response = GooglePlayApksResponse(listOf(standard.copy(unprotectedSplitApks = listOf(feature))))

        // WHEN
        val result = select(response, TrackType.INTERNAL) as AppResult.Success

        // THEN
        assertEquals(listOf(downloadUrl("standard")), result.value.downloadUrls)
    }

    private fun playApksWithProtection() = Gson().fromJson(
        """{"generatedApks":[{
            "certificateSha256Hash":"signing-key",
            "generatedSplitApks":[{"downloadId":"standard","variantId":2}],
            "unprotectedGeneratedSplitApks":[
                {"downloadId":"other","variantId":1},
                {"downloadId":"test-base","variantId":2},
                {"downloadId":"test-config","variantId":2,"splitId":"config.en"}
            ],
            "targetingInfo":{"variant":[{"variantNumber":1},{"variantNumber":2}]}
        }]}""",
        GooglePlayApksResponse::class.java,
    )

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

    private fun select(
        googlePlayApks: GooglePlayApksResponse,
        trackType: TrackType = TrackType.PRODUCTION,
    ): AppResult<DownloadableApkSet> =
        selector.selectForDevice(googlePlayApks, DataFixtures.packageName, DataFixtures.versionCode, trackType)

    private fun downloadUrl(downloadId: String) =
        "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${DataFixtures.packageName}/" +
            "generatedApks/${DataFixtures.versionCode}/downloads/$downloadId:download"
}
