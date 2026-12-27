package com.tomasrepcik.shipwing.storeapps.manage

import com.tomasrepcik.shipwing.downloads.ApkSetDownloadState
import com.tomasrepcik.shipwing.downloads.PACKAGE_OPERATION_CANCELLED_CONTEXT
import com.tomasrepcik.shipwing.history.InstallationResult
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.testing.AppInstallationFixture
import com.tomasrepcik.shipwing.testing.TestFixtures
import com.tomasrepcik.shipwing.testing.answer
import com.tomasrepcik.shipwing.testing.currentOperation
import com.tomasrepcik.shipwing.testing.installWithPermission
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ManageStoreAppUseCaseTest {
    private fun AppInstallationFixture.savedManualBuild(): StoreAppBuild {
        val build = TestFixtures.build().copy(
            track = "manual",
            trackType = TrackType.CLOSED,
            lifecycleStatus = "available",
        )
        val saved = TestFixtures.download(id = "manual-download").copy(track = build.track)
        downloads.downloads.value = AppResult.Success(listOf(saved))
        return build
    }

    @Test
    fun `Given rejected APKs when retrying then a fresh set is requested before installation`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        val rejected = TestFixtures.download().copy(rejected = true)
        fixture.downloads.downloads.value = AppResult.Success(listOf(rejected))

        // WHEN
        installWithPermission(fixture)
        runCurrent()

        // THEN
        assertEquals(1, fixture.downloads.requests.size)
        assertTrue(fixture.currentOperation() is AppInstallationState.Downloading)
        assertTrue(fixture.installer.installed.isEmpty())
    }

    @Test
    fun `Given a previous internal download when using the new selection then Play is queried again`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        fixture.downloads.downloads.value = AppResult.Success(listOf(TestFixtures.download(id = "old-id")))

        // WHEN
        installWithPermission(fixture)
        runCurrent()

        // THEN
        assertEquals(1, fixture.downloads.requests.size)
        assertTrue(fixture.installer.installed.isEmpty())
    }

    @Test
    fun `Given cached internal APKs when installing production then the standard build is downloaded`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        val production = TestFixtures.build().copy(track = "production", trackType = TrackType.PRODUCTION)
        fixture.apps.resolveResult = AppResult.Success(production)

        // WHEN
        installWithPermission(fixture, production)
        runCurrent()

        // THEN
        val request = fixture.downloads.requests.single()
        assertEquals(production, request.first)
        assertTrue(fixture.installer.installed.isEmpty())
    }

    @Test
    fun `Given a default production lane when a manual build installs then production is remembered`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        val app = TestFixtures.storeAppPackage().copy(latestBuild = TestFixtures.build().copy(track = "production"))
        fixture.apps.builds.value = AppResult.Success(listOf(checkNotNull(app.latestBuild)))
        fixture.downloads.downloadedApkSetResult = AppResult.Success(
            TestFixtures.downloadedApkSet(installedVersionCode = null),
        )
        val manualBuild = fixture.savedManualBuild()
        // WHEN
        installWithPermission(fixture, manualBuild)
        runCurrent()
        // THEN
        val tracks = (fixture.settings.selectedTracks.value as AppResult.Success).value
        assertEquals("production", tracks[TestFixtures.storeAppPackageId])
        assertTrue(fixture.currentOperation() is AppInstallationState.Installed)
    }

    @Test
    fun `Given a committed download when observations briefly omit it then installation continues`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        fixture.downloads.downloads.value = AppResult.Success(emptyList())
        fixture.downloads.downloadedApkSetResult = AppResult.Success(
            TestFixtures.downloadedApkSet(installedVersionCode = null),
        )
        installWithPermission(fixture)
        runCurrent()
        // WHEN
        fixture.downloads.downloads.value = AppResult.Success(emptyList())
        runCurrent()
        // THEN
        assertTrue(fixture.currentOperation() is AppInstallationState.Installed)
        assertEquals(1, fixture.installer.installed.size)
    }

    @Test
    fun `Given production selected when a manual build installs then production remains selected`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        fixture.settings.selectTrack(TestFixtures.storeAppPackageId, "production")
        fixture.downloads.downloadedApkSetResult = AppResult.Success(
            TestFixtures.downloadedApkSet(installedVersionCode = null),
        )
        val manualBuild = fixture.savedManualBuild()
        // WHEN
        installWithPermission(fixture, manualBuild)
        runCurrent()
        // THEN
        val tracks = (fixture.settings.selectedTracks.value as AppResult.Success).value
        assertEquals("production", tracks[TestFixtures.storeAppPackageId])
        assertTrue(fixture.currentOperation() is AppInstallationState.Installed)
    }

    @Test
    fun `Given a removed download when waiting for installation then the workflow stops`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        fixture.downloads.downloads.value = AppResult.Success(emptyList())
        installWithPermission(fixture)
        runCurrent()
        fixture.downloads.downloads.value = AppResult.Success(listOf(
            TestFixtures.download(state = ApkSetDownloadState.DOWNLOADING),
        ))
        runCurrent()
        fixture.downloads.downloadedApkSetResult = AppResult.Success(null)
        // WHEN account removal cancels the download and removes it from the repository stream.
        fixture.downloads.downloads.value = AppResult.Success(emptyList())
        runCurrent()
        // THEN
        assertTrue(fixture.currentOperation() is AppInstallationState.Failed)
        assertTrue(fixture.installer.installed.isEmpty())
        // WHEN the user starts a new attempt, the previous job must no longer block it.
        installWithPermission(fixture)
        runCurrent()
        // THEN
        assertEquals(2, fixture.downloads.requests.size)
    }

    @Test
    fun `Given production selected when installing a manual lookup fails then production remains selected`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.VALIDATION, "Install failed"))
        val fixture = AppInstallationFixture(
            StandardTestDispatcher(testScheduler), scope = backgroundScope, installResults = listOf(failure),
        )
        fixture.settings.selectTrack(TestFixtures.storeAppPackageId, "production")
        fixture.downloads.downloadedApkSetResult = AppResult.Success(
            TestFixtures.downloadedApkSet(installedVersionCode = null),
        )
        val manualBuild = fixture.savedManualBuild()
        // WHEN
        installWithPermission(fixture, manualBuild)
        runCurrent()
        // THEN
        assertTrue(fixture.currentOperation() is AppInstallationState.Failed)
        val tracks = (fixture.settings.selectedTracks.value as AppResult.Success).value
        assertEquals("production", tracks[TestFixtures.storeAppPackageId])
    }

    @Test
    fun `Given a named release when installing from cache then history keeps its original name`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        val build = TestFixtures.build().copy(releaseName = "Spring RC")
        fixture.downloads.downloadedApkSetResult = AppResult.Success(
            TestFixtures.downloadedApkSet(installedVersionCode = 40),
        )

        // WHEN
        installWithPermission(fixture, build)
        runCurrent()

        // THEN
        assertEquals(build.releaseName, fixture.attempts.single().releaseName)
        assertTrue(fixture.downloads.requests.isEmpty())
    }

    @Test
    fun `Given a cached update when installed then completion is reported`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        fixture.downloads.downloadedApkSetResult = AppResult.Success(
            TestFixtures.downloadedApkSet(installedVersionCode = 40)
        )
        // WHEN
        installWithPermission(fixture)
        runCurrent()
        // THEN
        assertTrue(fixture.currentOperation() is AppInstallationState.Installed)
        assertEquals(1, fixture.installer.installed.size)
        assertTrue(fixture.downloads.requests.isEmpty())
        assertEquals(0, fixture.apps.installedApps.fullRefreshes)
        assertEquals(listOf(TestFixtures.storeAppPackageId.packageName), fixture.apps.installedApps.refreshedPackages)
    }

    @Test
    fun `Given no cached APK when download completes then installation follows without another click`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        fixture.downloads.downloads.value = AppResult.Success(emptyList())
        fixture.downloads.downloadedApkSetResult = AppResult.Success(
            TestFixtures.downloadedApkSet(installedVersionCode = null)
        )
        // WHEN
        installWithPermission(fixture)
        runCurrent()
        assertTrue(fixture.currentOperation() is AppInstallationState.Downloading)
        fixture.downloads.downloads.value = AppResult.Success(listOf(TestFixtures.download()))
        runCurrent()
        // THEN
        assertEquals(1, fixture.installer.installed.size)
        assertTrue(fixture.currentOperation() is AppInstallationState.Installed)
    }

    @Test
    fun `Given a failed transfer when its status arrives then the actual error stays on the app`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        fixture.downloads.downloads.value = AppResult.Success(emptyList())
        val error = AppError(AppErrorCode.NETWORK, "transfer failed", context = mapOf("httpStatus" to "503"))
        // WHEN
        installWithPermission(fixture)
        runCurrent()
        fixture.downloads.downloads.value = AppResult.Success(listOf(
            TestFixtures.download(state = ApkSetDownloadState.FAILED).copy(failureError = error),
        ))
        runCurrent()
        // THEN
        assertEquals(error, (fixture.currentOperation() as AppInstallationState.Failed).error)
        assertTrue(fixture.installer.installed.isEmpty())
    }

    @Test
    fun `Given Wi-Fi drops while queued when the slot opens then only approval restarts the download`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        fixture.downloads.downloads.value = AppResult.Success(emptyList())
        installWithPermission(fixture)
        runCurrent()

        // WHEN
        val paused = TestFixtures.download(state = ApkSetDownloadState.NEEDS_CELLULAR_APPROVAL)
        fixture.downloads.downloads.value = AppResult.Success(listOf(paused))
        runCurrent()

        // THEN
        val prompt = fixture.currentOperation()
        assertTrue(prompt is InstallationPrompt.Cellular)
        assertEquals(listOf(paused.id), fixture.downloads.cancelled)
        assertEquals(listOf(false), fixture.downloads.requests.map { it.second })

        // WHEN
        fixture.answer(prompt)
        runCurrent()

        // THEN
        assertEquals(listOf(false, true), fixture.downloads.requests.map { it.second })
        assertTrue(fixture.currentOperation() is AppInstallationState.Downloading)
    }

    @Test
    fun `Given mobile approval when an older build downloads then downgrade still needs consent`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        fixture.downloads.downloads.value = AppResult.Success(emptyList())
        fixture.downloads.cellular = true
        val build = TestFixtures.build()
        val id = build.storeAppPackageId
        installWithPermission(fixture, build)
        runCurrent()
        val mobile = fixture.currentOperation(id)
        assertTrue(mobile is InstallationPrompt.Cellular)
        assertEquals(build.downloadSizeBytes, (mobile as InstallationPrompt.Cellular).sizeBytes)

        // WHEN
        fixture.answer(mobile)
        runCurrent()
        fixture.downloads.downloads.value = AppResult.Success(listOf(TestFixtures.download()))
        runCurrent()
        fixture.answer(mobile)
        runCurrent()

        // THEN
        val downgrade = fixture.currentOperation(id)
        assertTrue(downgrade is InstallationPrompt.Downgrade)
        assertTrue(fixture.attempts.isEmpty())
        assertTrue(fixture.installer.uninstalled.isEmpty())

        // WHEN
        fixture.answer(downgrade)
        runCurrent()

        // THEN
        assertEquals(listOf(id.packageName), fixture.installer.uninstalled)
        assertTrue(fixture.useCase.operations.value[id] is AppInstallationState.Installed)
        assertEquals(InstallationResult.COMPLETED, fixture.attempts.single().result)
    }

    @Test
    fun `Given a pending downgrade when dismissed then no attempt is recorded and retry is possible`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        val build = TestFixtures.build()
        installWithPermission(fixture, build)
        runCurrent()
        val previous = fixture.currentOperation(build.storeAppPackageId)

        // WHEN
        fixture.answer(previous, approved = false)
        runCurrent()
        installWithPermission(fixture, build)
        runCurrent()
        fixture.answer(previous)
        runCurrent()

        // THEN
        assertTrue(fixture.attempts.isEmpty())
        assertTrue(fixture.installer.uninstalled.isEmpty())
        assertTrue(fixture.currentOperation() is InstallationPrompt.Downgrade)
    }

    @Test
    fun `Given Android cancels when installing then one cancellation is recorded`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(
            AppError(AppErrorCode.CONFLICT, "Cancelled",
                context = mapOf(PACKAGE_OPERATION_CANCELLED_CONTEXT to "true")),
        )
        val fixture = AppInstallationFixture(
            StandardTestDispatcher(testScheduler), scope = backgroundScope, installResults = listOf(failure),
        )
        fixture.downloads.downloadedApkSetResult = AppResult.Success(
            TestFixtures.downloadedApkSet(installedVersionCode = null),
        )

        // WHEN
        installWithPermission(fixture)
        runCurrent()

        // THEN
        assertEquals(InstallationResult.CANCELLED, fixture.attempts.single().result)
        assertTrue(fixture.currentOperation() is AppInstallationState.Cancelled)
    }

    @Test
    fun `Given install access is denied when installing then no download or Android request starts`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        fixture.downloads.downloads.value = AppResult.Success(emptyList())
        fixture.useCase.install(TestFixtures.build())
        runCurrent()

        // WHEN
        fixture.answer(fixture.currentOperation(), approved = false)
        runCurrent()

        // THEN
        assertEquals(AppErrorCode.FORBIDDEN, (fixture.currentOperation() as AppInstallationState.Failed).error.code)
        assertTrue(fixture.downloads.requests.isEmpty())
        assertTrue(fixture.installer.installed.isEmpty())
    }

    @Test
    fun `Given an account awaits consent when removed then late approval cannot uninstall the app`() = runTest {
        // GIVEN
        val fixture = AppInstallationFixture(StandardTestDispatcher(testScheduler), scope = backgroundScope)
        installWithPermission(fixture)
        runCurrent()
        val downgrade = fixture.currentOperation()

        // WHEN
        fixture.useCase.stopManaging(TestFixtures.accountId)
        fixture.answer(downgrade)
        runCurrent()

        // THEN
        val operations = fixture.useCase.operations.value
        assertTrue(operations.isEmpty())
        assertTrue(fixture.installer.uninstalled.isEmpty())
        assertTrue(fixture.attempts.isEmpty())
    }

    @Test
    fun `Given Android rejects installation when completed then the app allows retry`() = runTest {
        // GIVEN
        val error = AppError(AppErrorCode.VALIDATION, "rejected")
        val failure = AppResult.Failure(error)
        val fixture = AppInstallationFixture(
            StandardTestDispatcher(testScheduler), scope = backgroundScope, installResults = listOf(failure),
        )
        fixture.downloads.downloadedApkSetResult = AppResult.Success(
            TestFixtures.downloadedApkSet(installedVersionCode = null)
        )
        // WHEN
        installWithPermission(fixture)
        runCurrent()
        // THEN
        assertEquals(error, (fixture.currentOperation() as AppInstallationState.Failed).error)
        // WHEN
        installWithPermission(fixture)
        runCurrent()
        // THEN
        assertTrue(fixture.currentOperation() is AppInstallationState.Installed)
    }
}
