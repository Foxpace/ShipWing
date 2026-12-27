package com.tomasrepcik.shipwing.testing

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

internal class InstallStoreAppEndToEndTest {
    @get:Rule val screens = ShipWingScreens()

    @Test
    fun givenAnAbsentAppWhenInstalledThenAndroidAndShipWingShowTheNewBuild() = screens.withFixture { fixture ->
        // GIVEN
        val target = findFixture()
        installer.assertVersion(target, null)

        // WHEN
        install(target)

        // THEN
        assertInstalled(target)
        details.assertSaved()
        assertEquals(1, fixture.downloadCount())
    }

    @Test
    fun givenAnInstalledBuildWhenReinstalledOfflineThenTheCachedApksAreReused() = screens.withFixture { fixture ->
        // GIVEN
        val target = installFixture()
        fixture.goOffline()

        // WHEN
        reinstall(target)

        // THEN
        assertInstalled(target)
        assertEquals(1, fixture.downloadCount())
    }

    @Test
    fun givenANewerBuildWhenUpdatedThenAndroidInstallsTheNewVersion() = screens.withFixture { fixture ->
        // GIVEN
        installFixture()
        fixture.publish(FixtureBuild.UPDATE)
        val target = findFixture()

        // WHEN
        update(target)

        // THEN
        assertInstalled(target)
        installer.assertVersion(target, FixtureBuild.UPDATE.code)
        assertEquals(2, fixture.downloadCount())
    }

    @Test
    fun givenAnAvailableBuildWhenAndroidCancelsThenRetryUsesTheCachedBuild() = screens.withFixture { fixture ->
        // GIVEN
        val target = findFixture()

        // WHEN
        apps.install(target)
        installer.cancel(target)

        // THEN
        apps.assertCancelled(target)
        installer.assertVersion(target, null)

        // WHEN
        apps.retryAfterCancellation(target)
        installer.confirmInstall(target)

        // THEN
        assertInstalled(target)
        assertEquals(1, fixture.downloadCount())
    }

    @Test
    fun givenANewerFixtureWhenDowngradeIsConfirmedThenAndroidInstallsTheOlderBuild() =
        screens.withFixture(FixtureBuild.UPDATE) { fixture ->
            // GIVEN
            val target = installFixture()
            apps.openDetails(target)
            details.assertInstalledVersion(FixtureBuild.UPDATE.code, "2.0")

            // WHEN
            details.installOlderBuild()
            details.confirmDowngrade()
            installer.confirmFixtureRemoval()
            installer.confirmInstall(target)

            // THEN
            details.assertInstalledVersion(FixtureBuild.FIRST.code, "1.0")
            installer.assertVersion(target, FixtureBuild.FIRST.code)
            assertEquals(2, fixture.downloadCount())
        }

    @Test
    fun givenPlayIsOfflineWhenTheUserReconnectsAndRetriesThenInstallationSucceeds() = screens.withFixture { fixture ->
        // GIVEN
        val target = findFixture()
        fixture.goOffline()

        // WHEN
        apps.install(target)

        // THEN
        installer.awaitFailureBeforeInstallation(target)
        apps.assertOffline(target)
        installer.assertVersion(target, null)
        assertEquals(0, fixture.downloadCount())

        // WHEN
        fixture.reconnect()
        apps.retryAfterReconnecting(target)
        installer.confirmInstall(target)

        // THEN
        assertInstalled(target)
        assertEquals(1, fixture.downloadCount())
    }
}
