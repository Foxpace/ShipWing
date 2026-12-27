package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.testing.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Test

class StoreAppDetailsTest {
    @Test
    fun `Given the same version on two tracks when looking up a build then the selected track wins`() {
        // GIVEN
        val internal = TestFixtures.build()
        val production = internal.copy(track = "production", trackType = TrackType.PRODUCTION)
        val details = StoreAppDetails(TestFixtures.storeAppPackage(), listOf(internal, production), null, emptySet())

        // WHEN
        val defaultBuild = details.buildForVersion(42)
        val selectedBuild = details.copy(selectedTrack = internal.track).buildForVersion(42)

        // THEN
        assertEquals(production, defaultBuild)
        assertEquals(internal, selectedBuild)
    }
}
