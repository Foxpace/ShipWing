package com.tomasrepcik.shipwing.downloads.installation

import com.tomasrepcik.shipwing.platform.DefaultDispatchersProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.tomasrepcik.shipwing.app.MainActivity
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.InstallSessionObserver
import com.tomasrepcik.shipwing.testing.PackageInstallerFixture
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class InstallSessionCleanupTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun givenAStagedApkWhenInstallationIsCancelledThenItsSessionIsAbandoned() = runBlocking {
        // GIVEN
        val confirmations = PackageConfirmationRequests()
        PackageInstallerFixture(confirmations).use { fixture ->
            val build = fixture.prepare()
            InstallSessionObserver().use { sessions ->
                val installation = async(DefaultDispatchersProvider().io) { fixture.installer.install(build) }
                withTimeout(30_000) { confirmations.requests.first() }

                // WHEN
                installation.cancelAndJoin()

                // THEN
                sessions.assertAbandoned()
            }
        }
    }

    @Test
    fun givenAMissingApkWhenStagingFailsThenItsSessionIsAbandoned() = runBlocking {
        // GIVEN
        PackageInstallerFixture(PackageConfirmationRequests()).use { fixture ->
            val build = fixture.prepare()
            fixture.deleteFiles(build)
            InstallSessionObserver().use { sessions ->
                // WHEN
                val result = withContext(DefaultDispatchersProvider().io) { fixture.installer.install(build) }

                // THEN
                assertTrue(result is AppResult.Failure)
                sessions.assertAbandoned()
            }
        }
    }
}
