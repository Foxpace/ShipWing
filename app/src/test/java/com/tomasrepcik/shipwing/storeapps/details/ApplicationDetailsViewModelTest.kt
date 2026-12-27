package com.tomasrepcik.shipwing.storeapps.details

import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.downloads.buildId
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.createUiText
import com.tomasrepcik.shipwing.storeapps.InstalledVersion
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.storeapps.icons.AppIconBytes
import com.tomasrepcik.shipwing.testing.TestFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ApplicationDetailsViewModelTest : ApplicationDetailsFixture() {
    @Test
    fun `Given download observation failed when retrying details then saved builds can be removed again`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            downloads.failNextObservation = true
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            val error = sut.state.value.error
            assertEquals(AppErrorCode.STORAGE, error?.code)

            // WHEN
            sut.onAction(ApplicationDetailsAction.RetryClicked)
            advanceUntilIdle()

            // THEN
            assertEquals(null, sut.state.value.error)
            val buildId = TestFixtures.build().id
            assertTrue(sut.state.value.canRemoveDownload(buildId))
        }

    @Test
    fun `Given downloaded builds when one is removed then metadata and other downloads remain`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val saved = TestFixtures.download()
            val other = saved.copy(id = "other", versionCode = 43)
            downloads.downloads.value = AppResult.Success(listOf(saved, other))
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            val builds = history.builds

            // WHEN
            sut.onAction(ApplicationDetailsAction.RemoveDownload(saved.buildId))
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(saved.id), downloads.deleted)
            assertEquals(setOf(other.buildId), history.downloadedBuilds)
            assertEquals(builds, history.builds)
            assertEquals(40L, sut.state.value.installedVersionCode)
            assertEquals(emptySet<StoreAppBuildId>(), sut.state.value.removingDownloads)
        }

    @Test
    fun `Given a version on two tracks when its internal download is removed then production stays saved`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val internal = TestFixtures.download()
            val production = internal.copy(track = "production", id = "production-download")
            downloads.downloads.value = AppResult.Success(listOf(internal, production))
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // WHEN
            sut.onAction(ApplicationDetailsAction.RemoveDownload(internal.buildId))
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(internal.id), downloads.deleted)
            assertEquals(setOf(production.buildId), history.downloadedBuilds)
        }

    @Test
    fun `Given removal fails when requested then the download and error remain available`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val error = AppError(
                AppErrorCode.STORAGE, "Removal failed",
            )
            downloads.deleteResult = AppResult.Failure(error)
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // WHEN
            sut.onAction(ApplicationDetailsAction.RemoveDownload(TestFixtures.build().id))
            advanceUntilIdle()

            // THEN
            assertEquals(error, sut.state.value.error)
            assertTrue(TestFixtures.build().id in history.downloadedBuilds)
            assertEquals(emptySet<StoreAppBuildId>(), sut.state.value.removingDownloads)
        }

    @Test
    fun `Given another account download when details open then it cannot be removed`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val otherId = TestFixtures.storeAppPackageId.copy(
                accountId = AccountId("other"),
            )
            downloads.downloads.value = AppResult.Success(listOf(TestFixtures.download(storeAppPackageId = otherId)))
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // WHEN
            sut.onAction(ApplicationDetailsAction.RemoveDownload(TestFixtures.build().id))
            advanceUntilIdle()

            // THEN
            assertEquals(emptySet<StoreAppBuildId>(), history.downloadedBuilds)
            assertTrue(downloads.deleted.isEmpty())
        }

    @Test
    fun `Given cached builds and a store app package when started then the SUT combines all sources`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isLoading)
            assertEquals(listOf(TestFixtures.build()), history.builds)
            assertEquals(40L, sut.state.value.installedVersionCode)
        }

    @Test
    fun `Given a nonnumeric version when lookup is requested then the SUT explains the validation error`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(ApplicationDetailsAction.VersionLookupChanged("forty-two"))

            // WHEN
            sut.onAction(ApplicationDetailsAction.LookupClicked)

            // THEN
            assertEquals(createUiText(R.string.details_numeric_version_required), sut.state.value.lookupMessage)
            assertTrue(storeApps.lookups.isEmpty())
        }

    @Test
    fun `Given a missing numeric version when lookup completes then the SUT reports it unavailable`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            storeApps.lookupResult = AppResult.Success(null)
            sut.onAction(ApplicationDetailsAction.VersionLookupChanged("99"))

            // WHEN
            sut.onAction(ApplicationDetailsAction.LookupClicked)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(99L), storeApps.lookups)
            assertEquals(
                createUiText(R.string.details_version_unavailable, 99L),
                sut.state.value.lookupMessage,
            )
        }

    @Test
    fun `Given app details when build search opens and closes then only the dialog visibility changes`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val builds = history.builds

            // WHEN
            sut.onAction(ApplicationDetailsAction.OpenBuildSearch)

            // THEN
            assertEquals(true, sut.state.value.showBuildSearch)
            assertEquals(builds, history.builds)

            // WHEN
            sut.onAction(ApplicationDetailsAction.CloseBuildSearch)

            // THEN
            assertEquals(false, sut.state.value.showBuildSearch)
        }
    @Test
    fun `Given builds on two lanes when the lane changes then only that lane is displayed`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val production = TestFixtures.build(versionCode = 41).copy(track = "production",
                trackType = TrackType.PRODUCTION)
            storeApps.builds.value = AppResult.Success(listOf(TestFixtures.build(), production))
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            assertEquals(production, history.latestBuild)

            // WHEN
            sut.onAction(ApplicationDetailsAction.TrackSelected("internal"))
            advanceUntilIdle()

            // THEN
            assertEquals("internal", history.track)
            assertEquals(listOf(TestFixtures.build()), sut.state.value.visibleBuilds)
        }

    @Test
    fun `Given two available updates when viewing details then only the latest update is primary`() {
        // GIVEN
        val latest = TestFixtures.build(versionCode = 42)
        val earlier = TestFixtures.build(versionCode = 41)
        val history = BuildHistory(app = TestFixtures.storeAppPackage(installedVersionCode = 40), latestBuild = latest)
        val state = ApplicationDetailsUiState(history = history)

        // WHEN
        val latestButton = state.installButtonFor(latest)
        val earlierButton = state.installButtonFor(earlier)

        // THEN
        assertTrue(latestButton.isPrimary)
        assertFalse(earlierButton.isPrimary)
        assertTrue(earlierButton.enabled)
    }

    @Test
    fun `Given a selected lane when another build is found then the lane and its latest build stay selected`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val found = TestFixtures.build(versionCode = 99).copy(track = "other")
            storeApps.lookupResult = AppResult.Success(found)
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            sut.onAction(ApplicationDetailsAction.TrackSelected("internal"))
            advanceUntilIdle()
            sut.onAction(ApplicationDetailsAction.OpenBuildSearch)
            sut.onAction(ApplicationDetailsAction.VersionLookupChanged("99"))

            // WHEN
            sut.onAction(ApplicationDetailsAction.LookupClicked)
            sut.onAction(ApplicationDetailsAction.LookupClicked)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(99L), storeApps.lookups)
            assertEquals(found, sut.state.value.foundBuild)
            assertEquals("internal", history.track)
            assertEquals(TestFixtures.build(), history.latestBuild)
            assertFalse(sut.state.value.isLookingUp)
            assertFalse(sut.state.value.showBuildSearch)
        }

    @Test
    fun `Given a pending lookup when the dialog closes then no late result is displayed`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(ApplicationDetailsAction.OpenBuildSearch)
            sut.onAction(ApplicationDetailsAction.VersionLookupChanged("42"))
            sut.onAction(ApplicationDetailsAction.LookupClicked)

            // WHEN
            sut.onAction(ApplicationDetailsAction.CloseBuildSearch)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isLookingUp)
            assertFalse(sut.state.value.showBuildSearch)
            assertEquals(null, sut.state.value.foundBuild)
        }

    @Test
    fun `Given a cancelled uninstall when confirmation arrives then the installed app is untouched`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            sut.onAction(ApplicationDetailsAction.UninstallClicked)
            sut.onAction(ApplicationDetailsAction.UninstallCancelled)

            // WHEN
            sut.onAction(ApplicationDetailsAction.UninstallConfirmed)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.confirmUninstall)
            assertTrue(fixture.installer.uninstalled.isEmpty())
            assertEquals(null, sut.state.value.installation)
        }

    @Test
    fun `Given a device version when the installed build changes then details use its new version name`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            storeApps.installedApps.deviceVersion = InstalledVersion(40, "1.2.0")
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            assertEquals("1.2.0", history.installedVersionName)

            // WHEN
            storeApps.installedApps.deviceVersion = InstalledVersion(42, "1.3.0-beta")
            val updated = TestFixtures.storeAppPackage(installedVersionCode = 42)
            storeApps.applications.value = AppResult.Success(listOf(updated))
            advanceUntilIdle()

            // THEN
            assertEquals("1.3.0-beta", history.installedVersionName)
        }

    @Test
    fun `Given a different device build when opening details then its version name stays hidden`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            storeApps.installedApps.deviceVersion = InstalledVersion(41, "1.2.1")

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals(40L, sut.state.value.installedVersionCode)
            assertEquals(null, history.installedVersionName)
        }

    @Test
    fun `Given an installed app when its version changes then details show the new icon`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            fixture.icons.bytes = byteArrayOf(1)
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            assertEquals(AppIconBytes.from(byteArrayOf(1)), sut.state.value.icon)

            // WHEN
            fixture.icons.bytes = byteArrayOf(2)
            val updated = TestFixtures.storeAppPackage(installedVersionCode = 42)
            storeApps.applications.value = AppResult.Success(listOf(updated))
            advanceUntilIdle()

            // THEN
            assertEquals(AppIconBytes.from(byteArrayOf(2)), sut.state.value.icon)
        }

    @Test
    fun `Given two tracks share a version when a different lane is found then the selected build stays visible`() {
        // GIVEN
        val selected = TestFixtures.build()
        val found = selected.copy(track = "closed")
        val state = ApplicationDetailsUiState(
            history = BuildHistory(lane = listOf(selected), latestBuild = selected),
            foundBuild = found,
        )

        // WHEN
        val visible = state.visibleBuilds

        // THEN
        assertEquals(listOf(selected, found), visible)
        assertEquals(listOf(selected), state.copy(foundBuild = selected).visibleBuilds)
    }
}
