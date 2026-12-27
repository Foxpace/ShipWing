package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

internal class LiveInstallTest {
    @get:Rule val screens = ShipWingScreens()
    private val fixture = LiveInstallFixture()

    @Test
    fun givenPlayAccessWhenInstallingTheLatestBuildThenTheExpectedAppOpens() = withTarget { target ->
        // GIVEN
        val installed = installer.version(target)

        // WHEN
        startInstallation(target, installed)
        if (installed == null) installer.confirmInstall(target) else installer.confirmUpdate(target)

        // THEN
        verifyResult(target)
    }

    @Test
    fun givenAnAbsentAppWhenInstalledFromPlayThenTheExpectedAppOpens() = withTarget { target ->
        // GIVEN
        check(installer.version(target) == null) { "Fresh install requires an absent target." }
        check(fixture.savedDownload(target) == null) { "Fresh install requires an empty target cache." }

        // WHEN
        install(target)

        // THEN
        verifyResult(target)
    }

    @Test
    fun givenASavedBuildWhenReinstalledThenTheSameDownloadIsUsed() = withTarget { target ->
        // GIVEN
        installer.assertVersion(target, checkNotNull(target.latestBuild).versionCode)
        val saved = checkNotNull(fixture.savedDownload(target)) { "No cached build for this track." }

        // WHEN
        reinstall(target)

        // THEN
        verifyResult(target)
        assertEquals(saved, fixture.savedDownload(target))
    }

    @Test
    fun givenAnOlderAppWhenUpdatedThenTheNewBuildOpens() = withTarget { target ->
        // GIVEN
        val installed = checkNotNull(installer.version(target)) { "Update requires an installed app." }
        check(installed < checkNotNull(target.latestBuild).versionCode) { "Update requires an older build." }

        // WHEN
        update(target)

        // THEN
        verifyResult(target)
    }

    @Test
    fun givenAnInstallRequestWhenCancelledThenTheInstalledVersionIsUnchanged() = withTarget { target ->
        // GIVEN
        val previous = installer.version(target)

        // WHEN
        startInstallation(target, previous)
        installer.cancel(target)

        // THEN
        apps.assertCancelled(target)
        installer.assertVersion(target, previous)
    }

    @Test
    fun givenNoInstallAccessWhenDismissedThenTheVersionAndDownloadStayUnchanged() =
        withTarget(expectAccess = false) { target ->
            // GIVEN
            val previous = installer.version(target)
            val saved = fixture.savedDownload(target)

            // WHEN
            startInstallation(target, previous)
            installer.leaveInstallPermissionOff()

            // THEN
            apps.assertPermissionDenied()
            installer.assertVersion(target, previous)
            assertEquals(saved, fixture.savedDownload(target))
        }

    private fun withTarget(expectAccess: Boolean = true, test: ShipWingScreens.(StoreAppPackage) -> Unit) {
        fixture.requireLiveRun(expectAccess)
        screens.open {
            val target = fixture.loadTarget()
            apps.find(target)
            test(target)
        }
    }

    private fun ShipWingScreens.startInstallation(target: StoreAppPackage, installed: Long?) {
        val version = checkNotNull(target.latestBuild).versionCode
        when {
            installed == null -> apps.install(target)
            installed == version -> apps.reinstall(target)
            installed < version -> apps.update(target)
            else -> error("Refusing to downgrade the installed app.")
        }
    }

    private fun ShipWingScreens.verifyResult(target: StoreAppPackage) {
        assertInstalled(target)
        fixture.launchText?.let { label -> externalApp.assertLaunches(target.storeAppPackageId.packageName, label) }
    }
}
