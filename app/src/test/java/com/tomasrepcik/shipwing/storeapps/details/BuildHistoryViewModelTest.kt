package com.tomasrepcik.shipwing.storeapps.details

import com.tomasrepcik.shipwing.downloads.buildId
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.UNLISTED
import com.tomasrepcik.shipwing.testing.TestFixtures
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BuildHistoryViewModelTest : ApplicationDetailsFixture() {
    private val visibleCodes get() = sut.state.value.visibleBuilds
        .map { it.versionCode }

    @Test
    fun `Given month old and retired builds when details open then all appear once in descending order`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val old = TestFixtures.build(versionCode = 39).copy(lifecycleStatus = UNLISTED)
            val monthOld = TestFixtures.build(versionCode = 41)
                .copy(discoveredAt = Instant.parse("2026-08-01T12:00:00Z"))
            val recent = TestFixtures.build().copy(discoveredAt = Instant.parse("2026-09-01T12:00:00Z"))
            storeApps.builds.value = AppResult.Success(listOf(old, recent, monthOld, old))

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(recent, monthOld, old), sut.state.value.visibleBuilds)
            assertTrue(checked.isEmpty())
        }

    @Test
    fun `Given a single build when details open then only confirmed numbers in the previous five appear`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            available += listOf(41L, 38L, 36L)

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(41L, 40L, 39L, 38L, 37L), checked)
            assertEquals(listOf(42L, 41L, 38L), visibleCodes)
            assertFalse(sut.state.value.showBuildSearch)
            assertTrue(storeApps.lookups.isEmpty())
        }

    @Test
    fun `Given build 136 when checking beyond the first five numbers then build 100 survives the gaps`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            storeApps.builds.value = AppResult.Success(listOf(TestFixtures.build(versionCode = 136)))
            available += 100L
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            assertEquals(81L..130L, earlierRange)

            // WHEN
            sut.onAction(ApplicationDetailsAction.CheckEarlierBuilds)
            sut.onAction(ApplicationDetailsAction.CheckEarlierBuilds)
            advanceUntilIdle()

            // THEN
            assertEquals((135L downTo 81L).toList(), checked)
            assertEquals(listOf(136L, 100L), visibleCodes)
            assertEquals(31L..80L, earlierRange)
        }

    @Test
    fun `Given a network failure when retrying then the search resumes at the failed number`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            available += listOf(41L, 38L)
            failedCode = 39L
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            assertEquals(37L..39L, earlierRange)
            assertEquals(listOf(42L, 41L), visibleCodes)

            // WHEN
            failedCode = null
            sut.onAction(ApplicationDetailsAction.CheckEarlierBuilds)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(41L, 40L, 39L, 39L, 38L, 37L), checked)
            assertEquals(listOf(42L, 41L, 38L), visibleCodes)
        }

    @Test
    fun `Given a slow lookup when cancelling then the remaining numbers stay unchecked`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            pendingCode = 40L
            available += 41L
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // WHEN
            sut.onAction(ApplicationDetailsAction.StopCheckingBuilds)
            advanceUntilIdle()

            // THEN
            assertEquals(37L..40L, earlierRange)
            assertEquals(listOf(41L, 40L), checked)
            assertEquals(listOf(42L, 41L), visibleCodes)
        }

    @Test
    fun `Given a low version and another lane when searching then known and nonpositive numbers are skipped`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val other = TestFixtures.build(versionCode = 2).copy(track = "closed")
            storeApps.builds.value = AppResult.Success(listOf(TestFixtures.build(versionCode = 4), other))

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(3L, 1L), checked)
            assertEquals(LongRange.EMPTY, earlierRange)
        }

    @Test
    fun `Given reports across lanes when viewing details then the other lane stays out of the list`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val other = TestFixtures.build(versionCode = 40).copy(track = "closed")
            storeApps.builds.value = AppResult.Success(listOf(other, TestFixtures.build()))
            reports = AppResult.Success(setOf(38L, 40L, 41L, 42L))

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(42L, 41L, 38L), visibleCodes)
            assertTrue(checked.isEmpty())
            assertEquals(listOf("closed", "internal"), history.tracks)
        }

    @Test
    fun `Given a reported build when details open then it has an install action below the latest build`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            reports = AppResult.Success(setOf(38L, 99L))

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            val state = sut.state.value
            val earlier = state.visibleBuilds.last()
            assertEquals(listOf(42L, 99L, 38L), visibleCodes)
            assertTrue(earlier.isManualLookup)
            assertTrue(state.installButtonFor(earlier).enabled)
            assertFalse(state.installButtonFor(earlier).isLatest)
            assertFalse(state.showBuildSearch)
            assertTrue(storeApps.lookups.isEmpty())
            assertEquals("internal", history.track)
        }

    @Test
    fun `Given a reported build when Play identifies its lane then it moves to that lane only`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            reports = AppResult.Success(setOf(38L))
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            assertEquals(listOf(42L, 38L), visibleCodes)
            val confirmed = TestFixtures.build(versionCode = 38).copy(track = "closed")

            // WHEN
            storeApps.builds.value = AppResult.Success(history.builds + confirmed)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(42L), visibleCodes)

            // WHEN
            sut.onAction(ApplicationDetailsAction.TrackSelected("closed"))
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(confirmed), sut.state.value.visibleBuilds)
        }

    @Test
    fun `Given a saved build when its lane becomes known then the original download can still be removed`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            reports = AppResult.Success(setOf(38L))
            val saved = TestFixtures.download().copy(track = "manual", versionCode = 38)
            downloads.downloads.value = AppResult.Success(listOf(saved))
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            val original = history.withoutLane.single()
            val confirmed = TestFixtures.build(versionCode = 38)

            // WHEN
            storeApps.builds.value = AppResult.Success(history.builds + confirmed)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(42L, 38L), visibleCodes)
            assertEquals(confirmed, history.updatedBuild(original))
            assertEquals(saved.buildId, history.previousDownload(confirmed))
            assertTrue(sut.state.value.canRemoveDownload(saved.buildId))
        }

    @Test
    fun `Given disabled mobile refresh when opening details on cellular then only local builds appear`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            network.cellular = true
            settings.setAllowCellularMetadata(false)
            reports = AppResult.Success(setOf(38L))

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(TestFixtures.build()), sut.state.value.visibleBuilds)
            assertTrue(checked.isEmpty())
        }

    @Test
    fun `Given unavailable reports when retrying then cached history stays usable and missing numbers load`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            reports = AppResult.Failure(AppError(AppErrorCode.NETWORK, "Offline"))
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            assertEquals(AppErrorCode.NETWORK, history.reportingError?.code)
            assertEquals(listOf(TestFixtures.build()), sut.state.value.visibleBuilds)

            // WHEN
            reports = AppResult.Success(setOf(38L))
            sut.onAction(ApplicationDetailsAction.RetryClicked)
            advanceUntilIdle()

            // THEN
            assertEquals(null, history.reportingError)
            assertEquals(listOf(42L, 38L), visibleCodes)
        }

    @Test
    fun `Given a retired lane when it opens then history remains without a current build`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val latest = TestFixtures.build().copy(lifecycleStatus = UNLISTED)
            val earlier = latest.copy(versionCode = 39)
            storeApps.builds.value = AppResult.Success(listOf(earlier, latest))

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(latest, earlier), sut.state.value.visibleBuilds)
            assertEquals(null, history.latestBuild)
        }

    @Test
    fun `Given an older build when found by number then it appears once below the latest`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val earlier = TestFixtures.build(versionCode = 39)
            storeApps.lookupResult = AppResult.Success(earlier)
            storeApps.builds.value = AppResult.Success(listOf(earlier, TestFixtures.build()))
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // WHEN
            sut.onAction(ApplicationDetailsAction.OpenBuildSearch)
            sut.onAction(ApplicationDetailsAction.VersionLookupChanged("39"))
            sut.onAction(ApplicationDetailsAction.LookupClicked)
            advanceUntilIdle()

            // THEN
            assertEquals(earlier, sut.state.value.foundBuild)
            assertEquals(listOf(TestFixtures.build(), earlier), sut.state.value.visibleBuilds)
        }
}
