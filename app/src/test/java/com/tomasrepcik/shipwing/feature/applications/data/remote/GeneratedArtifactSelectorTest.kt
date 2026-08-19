package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.test.DataFixtures
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class GeneratedArtifactSelectorTest {
    private lateinit var selector: GeneratedArtifactSelector

    @Before
    fun setUp() {
        selector = GeneratedArtifactSelector(DataFixtures.deviceProfile())
    }

    @Test
    fun `Given Google Play returns no signing key when artifacts are selected then the build is unavailable`() {
        // GIVEN
        val response = GeneratedApksResponse()

        // WHEN
        val result = select(response)

        // THEN
        assertFailure(result, AppErrorCode.NOT_FOUND, ArtifactAvailabilityReason.NO_ARTIFACTS)
    }

    @Test
    fun `Given an asset delivery build when artifacts are selected then unsupported delivery is reported`() {
        // GIVEN
        val response = DataFixtures.generatedResponse(
            universal = DataFixtures.generatedApk("universal"),
            assetSlices = listOf(GeneratedAssetPackSliceDto("asset", "assets", "slice")),
        )

        // WHEN
        val result = select(response)

        // THEN
        assertFailure(result, AppErrorCode.VALIDATION, ArtifactAvailabilityReason.ASSET_DELIVERY)
    }

    @Test
    fun `Given compatible splits when selected then the highest compatible variant is returned`() {
        // GIVEN
        val response = DataFixtures.generatedResponse(
            splits = listOf(
                DataFixtures.generatedApk("old-base", variant = 1),
                DataFixtures.generatedApk("new-base", variant = 2),
                DataFixtures.generatedApk("new-config", variant = 2),
            ),
            variants = listOf(
                DataFixtures.generatedVariant(1, minimumSdk = 21),
                DataFixtures.generatedVariant(2, minimumSdk = 34),
            ),
            certificate = "certificate",
        )

        // WHEN
        val result = select(response) as AppResult.Success

        // THEN
        assertEquals("certificate", result.value.certificateSha256Hash)
        assertEquals(
            listOf(downloadUrl("new-base"), downloadUrl("new-config")),
            result.value.urls,
        )
    }

    @Test
    fun `Given no split or standalone artifact when artifacts are selected then a universal APK is returned`() {
        // GIVEN
        val response = DataFixtures.generatedResponse(universal = DataFixtures.generatedApk("universal"))

        // WHEN
        val result = select(response) as AppResult.Success

        // THEN
        assertEquals(listOf(downloadUrl("universal")), result.value.urls)
    }

    @Test
    fun `Given a selected dynamic feature when artifacts are selected then unsupported delivery is reported`() {
        // GIVEN
        val response = DataFixtures.generatedResponse(
            universal = DataFixtures.generatedApk("feature", module = "payments"),
        )

        // WHEN
        val result = select(response)

        // THEN
        assertFailure(result, AppErrorCode.VALIDATION, ArtifactAvailabilityReason.DYNAMIC_FEATURE)
    }

    private fun assertFailure(
        result: AppResult<RemoteArtifactSet>,
        code: AppErrorCode,
        reason: ArtifactAvailabilityReason,
    ) {
        val failure = result as AppResult.Failure
        assertEquals(code, failure.error.code)
        assertEquals(reason.name, failure.error.context[GeneratedArtifactSelector.ARTIFACT_REASON_CONTEXT])
    }

    private fun select(response: GeneratedApksResponse): AppResult<RemoteArtifactSet> =
        selector.select(response, DataFixtures.packageName, DataFixtures.versionCode)

    private fun downloadUrl(downloadId: String) =
        "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${DataFixtures.packageName}/" +
            "generatedApks/${DataFixtures.versionCode}/downloads/$downloadId:download"
}
