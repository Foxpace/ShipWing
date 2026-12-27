package com.tomasrepcik.shipwing.storeapps.details

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.UNLISTED
import com.tomasrepcik.shipwing.testing.TestFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BuildLaneViewModelTest : ApplicationDetailsFixture() {
    private val phone = TestFixtures.build(versionCode = 236)
    private val watch = TestFixtures.build(versionCode = 36010160).copy(track = "wear:qa")
    private val visible get() = sut.state.value.visibleBuilds
    private val visibleCodes get() = visible.map { it.versionCode }

    @Test
    fun `Given separate Wear and phone numbers when changing lanes then each shows only its likely builds`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            storeApps.builds.value = AppResult.Success(listOf(phone, watch))
            settings.selectTrack(phone.storeAppPackageId, phone.track)
            reports = AppResult.Success(setOf(230L, 36010156L))

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(236L, 230L), visibleCodes)
            assertEquals(phone.track, history.likelyTrack(visible.last()))
            assertTrue(visible.last().isManualLookup)
            assertEquals(phone, history.latestBuild)

            // WHEN
            sut.onAction(ApplicationDetailsAction.TrackSelected(watch.track))
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(36010160L, 36010156L), visibleCodes)
            assertEquals(watch.track, history.likelyTrack(visible.last()))
            assertEquals(watch, history.latestBuild)
            assertTrue(checked.isEmpty())
        }

    @Test
    fun `Given only a phone report when opening Wear then the previous five Wear builds are checked`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            storeApps.builds.value = AppResult.Success(listOf(phone, watch))
            settings.selectTrack(watch.storeAppPackageId, watch.track)
            reports = AppResult.Success(setOf(230L))
            available += 36010156L

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals((36010159L downTo 36010155L).toList(), checked)
            assertEquals(listOf(36010160L, 36010156L), visibleCodes)
        }

    @Test
    fun `Given two similar phone lanes when a build is ambiguous then it has no specific lane hint`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val beta = phone.copy(track = "beta", versionCode = 237)
            storeApps.builds.value = AppResult.Success(listOf(phone, beta, watch))
            settings.selectTrack(phone.storeAppPackageId, beta.track)
            reports = AppResult.Success(setOf(230L, 36010156L))

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(237L, 230L), visibleCodes)
            assertEquals(null, history.likelyTrack(visible.last()))
        }

    @Test
    fun `Given a retired build when its number resembles another lane then the recorded lane wins`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val retired = phone.copy(versionCode = 36010156, lifecycleStatus = UNLISTED)
            storeApps.builds.value = AppResult.Success(listOf(phone, watch, retired))
            settings.selectTrack(phone.storeAppPackageId, phone.track)
            reports = AppResult.Success(setOf(retired.versionCode))

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(phone, retired), visible)
            assertEquals(null, history.likelyTrack(retired))
        }

    @Test
    fun `Given a likely Wear build when found by number then it appears without switching the phone lane`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            storeApps.builds.value = AppResult.Success(listOf(phone, watch))
            settings.selectTrack(phone.storeAppPackageId, phone.track)
            reports = AppResult.Success(setOf(230L, 36010156L))
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()
            val found = history.withoutLane.single { it.versionCode == 36010156L }
            storeApps.lookupResult = AppResult.Success(found)

            // WHEN
            sut.onAction(ApplicationDetailsAction.OpenBuildSearch)
            sut.onAction(ApplicationDetailsAction.VersionLookupChanged("36010156"))
            sut.onAction(ApplicationDetailsAction.LookupClicked)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(236L, 36010156L, 230L), visibleCodes)
            assertEquals(phone.track, history.track)
            assertEquals(watch.track, history.likelyTrack(found))
        }
}
