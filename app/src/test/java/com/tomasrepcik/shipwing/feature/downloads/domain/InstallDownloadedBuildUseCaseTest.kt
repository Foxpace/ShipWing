package com.tomasrepcik.shipwing.feature.downloads.domain

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.model.InstallationResult
import com.tomasrepcik.shipwing.core.model.InstallationAttempt
import com.tomasrepcik.shipwing.feature.downloads.domain.model.DownloadedApkSet
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildInstaller
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildInstallation
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildVerifier
import com.tomasrepcik.shipwing.feature.downloads.domain.model.APK_VERIFICATION_REASON_CONTEXT
import com.tomasrepcik.shipwing.feature.downloads.domain.usecase.InstallDownloadedBuildUseCase
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import com.tomasrepcik.shipwing.test.FakeDownloadRepository
import com.tomasrepcik.shipwing.test.TestFixtures
import java.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class InstallDownloadedBuildUseCaseTest {
    @Test
    fun `Given a verified older build when installation is confirmed then it is installed and recorded`() = runTest {
        // GIVEN
        val fixture = installationFixture()

        // WHEN
        val installationRequestResult = fixture.useCase.installOlderBuild("download-id")
        advanceUntilIdle()

        // THEN
        val installedPackage = fixture.installer.uninstalledPackages.single()
        val recordedAttempt = fixture.history.attempts.single()
        assertEquals(AppResult.Success(Unit), installationRequestResult)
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
            fixture.useCase.installOlderBuild("download-id")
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
            fixture.useCase.installOlderBuild("download-id")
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
        val first = async { fixture.useCase.installOlderBuild("download-id") }
        advanceUntilIdle()
        val second = async { fixture.useCase.installOlderBuild("download-id") }
        advanceUntilIdle()
        fixture.installer.releaseInstallation()
        runCurrent()
        advanceUntilIdle()

        // THEN
        assertEquals(AppResult.Success(Unit), first.await())
        assertEquals(AppResult.Success(Unit), second.await())
        assertEquals(1, fixture.installer.installedDownloads.size)
        assertEquals(1, fixture.history.attempts.size)
    }

    @Test
    fun `Given an accepted downloaded APK set when its row is removed then the queued attempt still has an outcome`() =
        runTest {
            // GIVEN
            val fixture = installationFixture()

            // WHEN
            val installationRequestResult = fixture.useCase.installOlderBuild("download-id")
            fixture.downloads.downloadedApkSetResult = AppResult.Success(null)
            advanceUntilIdle()

            // THEN
            assertEquals(AppResult.Success(Unit), installationRequestResult)
            assertEquals(1, fixture.installer.installedDownloads.size)
            val recordedAttempt = fixture.history.attempts.single()
            assertEquals(InstallationResult.COMPLETED, recordedAttempt.result)
        }

    private fun TestScope.installationFixture(
        verification: AppResult<Unit> = AppResult.Success(Unit),
        holdInstallation: Boolean = false,
    ): InstallationFixture {
        val fakeDownloadRepository = FakeDownloadRepository()
        val recordingVerifier = RecordingVerifier(verification)
        val recordingInstaller = RecordingInstaller(holdInstallation)
        val recordingHistory = RecordingHistory()
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val useCase = InstallDownloadedBuildUseCase(
            downloadRepository = fakeDownloadRepository,
            downloadedBuildInstallation = DownloadedBuildInstallation(recordingVerifier, recordingInstaller),
            historyRepository = recordingHistory,
            applicationScope = backgroundScope,
            dispatchers = TestDispatchers(testDispatcher),
            clock = Clock.systemUTC(),
        )
        return InstallationFixture(fakeDownloadRepository, recordingInstaller, recordingHistory, useCase)
    }

    private data class InstallationFixture(
        val downloads: FakeDownloadRepository,
        val installer: RecordingInstaller,
        val history: RecordingHistory,
        val useCase: InstallDownloadedBuildUseCase,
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

    private class TestDispatchers(
        override val io: CoroutineDispatcher,
    ) : DispatchersProvider {
        override val default: CoroutineDispatcher = io
    }
}
