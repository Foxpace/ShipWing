package com.tomasrepcik.shipwing.downloads.installation

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.tomasrepcik.shipwing.app.MainActivity
import com.tomasrepcik.shipwing.testing.AndroidInstallerRobot
import com.tomasrepcik.shipwing.testing.FixtureBuild
import com.tomasrepcik.shipwing.testing.PackageInstallerFixture
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class AndroidPackageInstallerTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val android = AndroidInstallerRobot(compose)

    @Test
    fun givenEncryptedApkWhenInstalledThenAndroidConfirmsAndSystemIconBecomesAvailable() = runBlocking {
        // GIVEN
        PackageInstallerFixture().use { fixture ->
            val first = fixture.prepare()
            val app = fixture.app
            assertNull(fixture.installedIcon())

            // WHEN
            fixture.install(first) { android.confirmInstall(app) }

            // THEN
            android.assertVersion(app, first.versionCode)
            assertNotNull(fixture.installedIcon())

            // WHEN
            fixture.install(first.copy(installedVersionCode = first.versionCode)) { android.confirmUpdate(app) }

            // THEN
            android.assertVersion(app, first.versionCode)

            // WHEN
            val update = fixture.store(FixtureBuild.UPDATE, first.versionCode)
            fixture.install(update) { android.confirmUpdate(app) }

            // THEN
            android.assertVersion(app, update.versionCode)

            // WHEN
            fixture.uninstall { android.confirmFixtureRemoval() }

            // THEN
            android.assertVersion(app, null)
            assertNull(fixture.installedIcon())
        }
    }
}
