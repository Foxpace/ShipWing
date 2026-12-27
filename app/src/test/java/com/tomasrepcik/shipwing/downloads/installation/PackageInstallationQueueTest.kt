package com.tomasrepcik.shipwing.downloads.installation

import com.tomasrepcik.shipwing.testing.TestClock
import com.tomasrepcik.shipwing.downloads.APK_VERIFICATION_REASON_CONTEXT
import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.history.HistoryRepository
import com.tomasrepcik.shipwing.storeapps.InstallationAction
import com.tomasrepcik.shipwing.history.InstallationAttempt
import com.tomasrepcik.shipwing.history.InstallationResult
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.TestDispatchers
import com.tomasrepcik.shipwing.testing.FakeDownloadRepository
import com.tomasrepcik.shipwing.testing.FakeInstalledAppsRepository
import com.tomasrepcik.shipwing.testing.TestFixtures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PackageInstallationQueueTest {
    @Test
    fun `Given a verified older build when installation is confirmed then it is installed and recorded`() = runTest {
        // GIVEN
        val fixture = installationFixture()

        // WHEN
        val installationRequestResult = fixture.queue.install("download-id", "Spring RC", olderBuildApproved = true)
        advanceUntilIdle()

        // THEN
        val installedPackage = fixture.installer.uninstalledPackages.single()
        val recordedAttempt = fixture.history.attempts.single()
        assertEquals(AppResult.Success(PackageChange.INSTALLED), installationRequestResult)
        assertEquals(TestFixtures.storeAppPackageId.packageName, installedPackage)
        assertEquals(listOf("download-id"), fixture.downloads.installed)
        assertEquals(InstallationResult.COMPLETED, recordedAttempt.result)
    }

    @Test
    fun `Given Android installs successfully when local bookkeeping fails then completion remains caller visible`() =
        runTest {
            // GIVEN
            val fixture = installationFixture()
            fixture.downloads.markInstalledResult = AppResult.Failure(
                AppError(AppErrorCode.STORAGE, "Installed-build bookkeeping failed"),
            )

            // WHEN
            fixture.queue.install("download-id", "Spring RC", olderBuildApproved = true)
            advanceUntilIdle()

            // THEN
            assertEquals(1, fixture.installer.installedDownloads.size)
            val recordedAttempt = fixture.history.attempts.single()
            val recordedResult = recordedAttempt.result
            assertEquals(InstallationResult.COMPLETED, recordedResult)
        }

    @Test
    fun `Given an unsafe APK set when installation is confirmed then Android is untouched and failure is recorded`() =
        runTest {
            // GIVEN
            val verificationError = AppError(
                AppErrorCode.VALIDATION,
                "Package-name check failed",
                context = mapOf(APK_VERIFICATION_REASON_CONTEXT to "PACKAGE_NAME"),
            )
            val fixture = installationFixture(AppResult.Failure(verificationError))

            // WHEN
            fixture.queue.install("download-id", "Spring RC", olderBuildApproved = true)
            advanceUntilIdle()

            // THEN
            val uninstalledPackages = fixture.installer.uninstalledPackages
            val installedDownloads = fixture.installer.installedDownloads
            val recordedAttempt = fixture.history.attempts.single()
            assertTrue(uninstalledPackages.isEmpty())
            assertTrue(installedDownloads.isEmpty())
            assertEquals(listOf("download-id"), fixture.downloads.notInstallable.map { it.first })
            assertEquals(InstallationResult.FAILED, recordedAttempt.result)
        }

    @Test
    fun `Given the same older build is confirmed twice when installation starts then it runs once`() = runTest {
        // GIVEN
        val fixture = installationFixture(holdInstallation = true)

        // WHEN
        val first = async { fixture.queue.install("download-id", "Spring RC", olderBuildApproved = true) }
        advanceUntilIdle()
        val second = async { fixture.queue.install("download-id", "Spring RC", olderBuildApproved = true) }
        advanceUntilIdle()
        fixture.installer.releaseInstallation()
        runCurrent()
        advanceUntilIdle()

        // THEN
        assertEquals(AppResult.Success(PackageChange.INSTALLED), first.await())
        assertEquals(AppErrorCode.CONFLICT, (second.await() as AppResult.Failure).error.code)
        assertEquals(1, fixture.installer.installedDownloads.size)
        assertEquals(1, fixture.history.attempts.size)
    }

    @Test
    fun `Given a queued install when its saved build disappears then Android only installs the first build`() =
        runTest {
            // GIVEN
            val fixture = installationFixture(holdInstallation = true, installedVersion = 40)
            val first = async { fixture.queue.install("download-id", "Spring RC", olderBuildApproved = false) }
            runCurrent()
            val queued = async { fixture.queue.install("other-id", "Spring RC", olderBuildApproved = false) }
            runCurrent()

            // WHEN
            fixture.downloads.downloadedApkSetResult = AppResult.Success(null)
            fixture.installer.releaseInstallation()

            // THEN
            assertEquals(AppResult.Success(PackageChange.INSTALLED), first.await())
            assertEquals(AppErrorCode.NOT_FOUND, (queued.await() as AppResult.Failure).error.code)
            assertEquals(1, fixture.installer.installedDownloads.size)
            assertEquals(1, fixture.history.attempts.size)
        }

    @Test
    fun `Given an active install when another app is uninstalled then Android handles one change at a time`() =
        runTest {
            // GIVEN
            val fixture = installationFixture(holdInstallation = true, installedVersion = 40)
            val installing = async { fixture.queue.install("download-id", "Spring RC", olderBuildApproved = false) }
            runCurrent()

            // WHEN
            val uninstalling = async { fixture.queue.uninstall("example.other") }
            runCurrent()
            val callsDuringInstall = fixture.installer.uninstalledPackages.toList()
            fixture.installer.releaseInstallation()

            // THEN
            assertTrue(callsDuringInstall.isEmpty())
            assertEquals(AppResult.Success(PackageChange.INSTALLED), installing.await())
            assertEquals(AppResult.Success(PackageChange.UNINSTALLED), uninstalling.await())
            assertEquals(listOf("example.other"), fixture.installer.uninstalledPackages)
        }

    @Test
    fun `Given a stale newer installed version when updating then the current app is never uninstalled`() = runTest {
        // GIVEN
        val fixture = installationFixture(installedVersion = 40)

        // WHEN
        val result = fixture.queue.install("download-id", "Spring RC", olderBuildApproved = true)

        // THEN
        assertEquals(AppResult.Success(PackageChange.INSTALLED), result)
        assertTrue(fixture.installer.uninstalledPackages.isEmpty())
        val attempt = fixture.history.attempts.single()
        assertEquals(InstallationAction.UPDATE, attempt.action)
    }

    @Test
    fun `Given a newer installed version when approval is missing then no package is changed`() = runTest {
        // GIVEN
        val fixture = installationFixture(installedVersion = 50)
        fixture.downloads.downloadedApkSetResult = AppResult.Success(
            TestFixtures.downloadedApkSet(installedVersionCode = 40),
        )

        // WHEN
        val result = fixture.queue.install("download-id", "Spring RC", olderBuildApproved = false)

        // THEN
        assertEquals(AppResult.Success(PackageChange.AWAITING_DOWNGRADE_APPROVAL), result)
        assertTrue(fixture.history.attempts.isEmpty())
        assertTrue(fixture.installer.uninstalledPackages.isEmpty())
        assertTrue(fixture.installer.installedDownloads.isEmpty())
    }

    private fun TestScope.installationFixture(
        verification: AppResult<Unit> = AppResult.Success(Unit),
        holdInstallation: Boolean = false,
        installedVersion: Long? = 43,
    ): InstallationFixture {
        val fakeDownloadRepository = FakeDownloadRepository()
        val recordingVerifier = RecordingVerifier(verification)
        val recordingInstaller = RecordingInstaller(holdInstallation)
        val recordingHistory = RecordingHistory()
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val queue = PackageInstallationQueue(
            downloadRepository = fakeDownloadRepository,
            verifier = recordingVerifier,
            installer = recordingInstaller,
            attempts = RecordInstallationAttempt(recordingHistory, TestClock()),
            dispatchers = TestDispatchers(testDispatcher),
            installedPackages = FakeInstalledAppsRepository { installedVersion },
        )
        return InstallationFixture(fakeDownloadRepository, recordingInstaller, recordingHistory, queue)
    }

    private data class InstallationFixture(
        val downloads: FakeDownloadRepository,
        val installer: RecordingInstaller,
        val history: RecordingHistory,
        val queue: PackageInstallationQueue,
    )

    private class RecordingVerifier(
        private val verificationResult: AppResult<Unit>,
    ) : DownloadedBuildVerifier {
        override fun verifyInstallable(downloadedApkSet: DownloadedApkSet): AppResult<Unit> = verificationResult
    }

    private class RecordingInstaller(holdInstallation: Boolean) : DownloadedBuildInstaller {
        val uninstalledPackages = mutableListOf<String>()
        val installedDownloads = mutableListOf<DownloadedApkSet>()
        private val installationGate = if (holdInstallation) CompletableDeferred<Unit>() else null

        override fun isShipWingPackage(packageName: String): Boolean = false

        override suspend fun uninstall(packageName: String): AppResult<Unit> {
            uninstalledPackages += packageName
            return AppResult.Success(Unit)
        }

        override suspend fun install(downloadedApkSet: DownloadedApkSet): AppResult<Unit> {
            installationGate?.await()
            installedDownloads += downloadedApkSet
            return AppResult.Success(Unit)
        }

        fun releaseInstallation() {
            installationGate?.complete(Unit)
        }
    }

    private class RecordingHistory : HistoryRepository {
        val attempts = mutableListOf<InstallationAttempt>()

        override fun observeHistory(): Flow<AppResult<List<InstallationAttempt>>> = emptyFlow()

        override suspend fun record(attempt: InstallationAttempt): AppResult<Unit> {
            attempts += attempt
            return AppResult.Success(Unit)
        }

        override suspend fun cleanup(): AppResult<Unit> = AppResult.Success(Unit)
    }
}
