package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.test.DataFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleCatalogMappingsTest {
    private val device = DataFixtures.deviceProfile()

    @Test
    fun `Given a reporting application has a blank name when mapped then its package name is used`() {
        // GIVEN
        val application = ReportingApp(packageName = "com.example.app", displayName = " ")

        // WHEN
        val remote = application.toRemote()

        // THEN
        assertEquals("com.example.app", remote.displayName)
    }

    @Test
    fun `Given release version codes include invalid text when mapped then only numeric releases are retained`() {
        // GIVEN
        val release = ReportingReleaseDto(displayName = null, versionCodes = listOf("42", "invalid"))
        val track = ReportingTrackDto(displayName = "Internal", type = "INTERNAL")

        // WHEN
        val remote = release.toRemote("com.example.app", track)

        // THEN
        assertEquals(1, remote.size)
        assertEquals(42L, remote.single().versionCode)
        assertEquals("Version 42", remote.single().releaseName)
        assertEquals(TrackType.INTERNAL, remote.single().trackType)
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
        val types = tracks.map(ReportingTrackDto::trackType)

        // THEN
        assertEquals(
            listOf(TrackType.PRODUCTION, TrackType.OPEN, TrackType.INTERNAL, TrackType.CLOSED),
            types,
        )
    }

    @Test
    fun `Given targeting has no restrictions when compatibility is checked then the device is accepted`() {
        // GIVEN
        val targeting = ApkTargetingDto()

        // WHEN
        val compatible = targeting.isCompatible(device)

        // THEN
        assertTrue(compatible)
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
        val compatible = targeting.isCompatible(device)

        // THEN
        assertTrue(compatible)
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
        assertFalse(compatibility.any { compatible -> compatible })
    }
}
