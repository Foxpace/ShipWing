package com.tomasrepcik.shipwing.testing

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

internal class InstallSourceAccessTest {
    @get:Rule val screens = ShipWingScreens()

    @Test
    fun givenNoInstallAccessWhenSettingsAreDismissedThenNoApksAreRequested() =
        screens.withFixture(allowInstalls = false) { fixture ->
            // GIVEN
            val target = findFixture()

            // WHEN
            apps.install(target)
            installer.leaveInstallPermissionOff()

            // THEN
            apps.assertPermissionDenied()
            installer.assertVersion(target, null)
            assertEquals(0, fixture.downloadCount())
        }
}
