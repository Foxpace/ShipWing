package com.tomasrepcik.shipwing.storeapps.googleplay

import com.google.gson.Gson
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.testing.DataFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GooglePlayStoreAppDtosTest {
    private val device = DataFixtures.deviceProfile()

    @Test
    fun `Given an x86_64 device when Google uses X86_64 then the ABI matches`() {
        // GIVEN
        val targeting = ApkTargetingDto(abiTargeting = AbiTargetingDto(listOf(AbiDto("X86_64"))))
        val x86Device = device.copy(supportedAbis = listOf("x86_64"))

        // WHEN
        val compatible = targeting.isCompatible(x86Device)

        // THEN
        assertTrue(compatible)
    }

    @Test
    fun `Given an x86 only device when an APK requires x86_64 then the ABI is rejected`() {
        // GIVEN
        val targeting = ApkTargetingDto(abiTargeting = AbiTargetingDto(listOf(AbiDto("X86_64"))))
        val x86Device = device.copy(supportedAbis = listOf("x86"))

        // WHEN
        val compatible = targeting.isCompatible(x86Device)

        // THEN
        assertFalse(compatible)
    }

    @Test
    fun `Given Google generated APK JSON when decoded then it becomes a Google Play APK set`() {
        // GIVEN
        val responseJson = """
            {
              "generatedApks": [
                {
                  "certificateSha256Hash": "certificate",
                  "generatedSplitApks": [
                    { "downloadId": "base", "moduleName": "base", "variantId": 2 }
                  ]
                }
              ]
            }
        """.trimIndent()

        // WHEN
        val googlePlayApks = Gson().fromJson(responseJson, GooglePlayApksResponse::class.java)

        // THEN
        val signingKey = googlePlayApks.apkSetsBySigningKey.orEmpty().single()
        assertEquals("certificate", signingKey.certificateSha256Hash)
        val downloadedApkId = googlePlayApks.apkSetsBySigningKey.orEmpty()
            .single()
            .splitApks.orEmpty()
            .single()
            .downloadId
        assertEquals("base", downloadedApkId)
    }

    @Test
    fun `Given a reporting store app has a blank name when mapped then its package name is used`() {
        // GIVEN
        val storeAppPackage = ReportingApp(packageName = "com.example.app", displayName = " ")

        // WHEN
        val remoteStoreAppPackage = storeAppPackage.toRemote()

        // THEN
        assertEquals("com.example.app", remoteStoreAppPackage.displayName)
    }

    @Test
    fun `Given release version codes include invalid text when mapped then only numeric releases are kept`() {
        // GIVEN
        val release = ReportingReleaseDto(displayName = null, versionCodes = listOf("42", "invalid"))
        val track = ReportingTrackDto(displayName = "Internal", type = "INTERNAL")

        // WHEN
        val remoteReleases = release.toRemote("com.example.app", track)

        // THEN
        assertEquals(1, remoteReleases.size)
        assertEquals(42L, remoteReleases.single().versionCode)
        assertEquals("", remoteReleases.single().releaseName)
        assertEquals(TrackType.INTERNAL, remoteReleases.single().trackType)
    }

    @Test
    fun `Given every reporting track category when mapped then each domain track type is recognized`() {
        // GIVEN
        val tracks = listOf(
            ReportingTrackDto("Production", "production"),
            ReportingTrackDto("Beta", "openTesting"),
            ReportingTrackDto("Internal", "internalTesting"),
            ReportingTrackDto("Alpha", "closedTesting"),
        )

        // WHEN
        val trackTypes = tracks.map(ReportingTrackDto::toTrackType)

        // THEN
        assertEquals(
            listOf(TrackType.PRODUCTION, TrackType.OPEN, TrackType.INTERNAL, TrackType.CLOSED),
            trackTypes,
        )
    }

    @Test
    fun `Given targeting has no restrictions when compatibility is checked then the device is accepted`() {
        // GIVEN
        val targeting = ApkTargetingDto()

        // WHEN
        val isCompatible = targeting.isCompatible(device)

        // THEN
        assertTrue(isCompatible)
    }

    @Test
    fun `Given targeting matches SDK ABI and density when compatibility is checked then the device is accepted`() {
        // GIVEN
        val targeting = ApkTargetingDto(
            abiTargeting = AbiTargetingDto(listOf(AbiDto("ARM64_V8A"))),
            screenDensityTargeting = DensityTargetingDto(listOf(DensityDto(densityAlias = "XXHDPI"))),
            sdkVersionTargeting = SdkTargetingDto(listOf(SdkDto(min = 34))),
        )

        // WHEN
        val isCompatible = targeting.isCompatible(device)

        // THEN
        assertTrue(isCompatible)
    }

    @Test
    fun `Given one targeting dimension mismatches when compatibility is checked then the device is rejected`() {
        // GIVEN
        val targetings = listOf(
            ApkTargetingDto(sdkVersionTargeting = SdkTargetingDto(listOf(SdkDto(min = 36)))),
            ApkTargetingDto(abiTargeting = AbiTargetingDto(listOf(AbiDto("X86")))),
            ApkTargetingDto(screenDensityTargeting = DensityTargetingDto(listOf(DensityDto(density = 320)))),
        )

        // WHEN
        val compatibility = targetings.map { targeting -> targeting.isCompatible(device) }

        // THEN
        assertFalse(compatibility.any { isCompatible -> isCompatible })
    }
}
