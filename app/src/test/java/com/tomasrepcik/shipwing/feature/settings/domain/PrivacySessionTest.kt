package com.tomasrepcik.shipwing.feature.settings.domain

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.ShipWingSettings
import com.tomasrepcik.shipwing.feature.settings.domain.usecase.PRIVACY_LOCK_TIMEOUT_MILLIS
import com.tomasrepcik.shipwing.feature.settings.domain.usecase.PrivacySession
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent as advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PrivacySessionTest {
    @Test
    fun `Given a stale persisted background time when started then the session restores locked state`() = runTest {
        // GIVEN
        val settings = enabledSettings()
        settings.backgroundedResult = AppResult.Success(1_000L)
        val clock = MutableClock(1_000L + PRIVACY_LOCK_TIMEOUT_MILLIS)
        val sut = PrivacySession(settings, clock, backgroundScope)

        // WHEN
        sut.start()
        advanceUntilIdle()

        // THEN
        assertTrue(sut.state.value.isReady)
        assertTrue(sut.state.value.isLocked)
        assertEquals(1, settings.consumeBackgroundedCalls)
    }

    @Test
    fun `Given an enabled unlocked session when ten background minutes pass then foregrounding locks it`() = runTest {
        // GIVEN
        val settings = enabledSettings()
        val clock = MutableClock(1_000L)
        val sut = PrivacySession(settings, clock, backgroundScope)
        sut.start()
        advanceUntilIdle()
        sut.applicationEnteredBackground()
        advanceUntilIdle()

        // WHEN
        clock.epochMillis = 1_000L + PRIVACY_LOCK_TIMEOUT_MILLIS
        sut.applicationEnteredForeground()
        advanceUntilIdle()

        // THEN
        assertTrue(sut.state.value.isLocked)
        assertEquals(1_000L, settings.recordedBackgroundedAt)
        assertEquals(2, settings.consumeBackgroundedCalls)
    }

    @Test
    fun `Given less than ten background minutes when foregrounded then the session stays unlocked`() = runTest {
        // GIVEN
        val settings = enabledSettings()
        val clock = MutableClock(1_000L)
        val sut = PrivacySession(settings, clock, backgroundScope)
        sut.start()
        advanceUntilIdle()
        sut.applicationEnteredBackground()
        advanceUntilIdle()

        // WHEN
        clock.epochMillis = 1_000L + PRIVACY_LOCK_TIMEOUT_MILLIS - 1L
        sut.applicationEnteredForeground()
        advanceUntilIdle()

        // THEN
        assertFalse(sut.state.value.isLocked)
    }

    @Test
    fun `Given the clock moved backwards while backgrounded when foregrounded then the session fails closed`() =
        runTest {
            // GIVEN
            val settings = enabledSettings()
            val clock = MutableClock(2_000L)
            val sut = PrivacySession(settings, clock, backgroundScope)
            sut.start()
            advanceUntilIdle()
            sut.applicationEnteredBackground()
            advanceUntilIdle()

            // WHEN
            clock.epochMillis = 1_000L
            sut.applicationEnteredForeground()
            advanceUntilIdle()

            // THEN
            assertTrue(sut.state.value.isLocked)
        }

    @Test
    fun `Given a locked session when authentication succeeds then it unlocks`() = runTest {
        // GIVEN
        val settings = enabledSettings()
        settings.backgroundedResult = AppResult.Success(0L)
        val sut = PrivacySession(settings, MutableClock(PRIVACY_LOCK_TIMEOUT_MILLIS), backgroundScope)
        sut.start()
        advanceUntilIdle()

        // WHEN
        sut.unlockAfterAuthentication()
        advanceUntilIdle()

        // THEN
        assertFalse(sut.state.value.isLocked)
    }

    @Test
    fun `Given authenticated privacy changes when submitted then the session owns their persistence and state`() =
        runTest {
            // GIVEN
            val settings = enabledSettings()
            settings.backgroundedResult = AppResult.Success(0L)
            val sut = PrivacySession(settings, MutableClock(PRIVACY_LOCK_TIMEOUT_MILLIS), backgroundScope)
            sut.start()
            advanceUntilIdle()

            // WHEN
            val disableResult = sut.changePrivacyLockAfterAuthentication(false)
            val enableResult = sut.changePrivacyLockAfterAuthentication(true)
            advanceUntilIdle()

            // THEN
            assertTrue(disableResult is AppResult.Success)
            assertTrue(enableResult is AppResult.Success)
            val currentSettings = sut.state.value.settings
            assertTrue(currentSettings.privacyLockEnabled)
            assertFalse(sut.state.value.isLocked)
        }

    @Test
    fun `Given startup storage fails when started then the session is ready locked and exposes the failure`() =
        runTest {
            // GIVEN
            val error = AppError(AppErrorCode.STORAGE, "settings unavailable")
            val settings = FakeSettingsRepository(initialSettings = AppResult.Failure(error))
            val sut = PrivacySession(settings, MutableClock(0L), backgroundScope)

            // WHEN
            sut.start()
            advanceUntilIdle()

            // THEN
            assertTrue(sut.state.value.isReady)
            assertTrue(sut.state.value.isLocked)
            assertEquals(error, sut.state.value.error)
        }

    @Test
    fun `Given background persistence fails when backgrounded then the session exposes the failure`() = runTest {
        // GIVEN
        val error = AppError(AppErrorCode.STORAGE, "timestamp unavailable")
        val settings = enabledSettings()
        settings.recordBackgroundedResult = AppResult.Failure(error)
        val sut = PrivacySession(settings, MutableClock(1_000L), backgroundScope)
        sut.start()
        advanceUntilIdle()

        // WHEN
        sut.applicationEnteredBackground()
        advanceUntilIdle()

        // THEN
        assertEquals(error, sut.state.value.error)
    }

    @Test
    fun `Given repeated start calls when the session is already running then settings has one collector`() = runTest {
        // GIVEN
        val settings = enabledSettings()
        val sut = PrivacySession(settings, MutableClock(0L), backgroundScope)

        // WHEN
        repeat(3) { sut.start() }
        advanceUntilIdle()

        // THEN
        assertEquals(1, settings.observeSettingsCalls)
        assertEquals(1, settings.consumeBackgroundedCalls)
    }

    private fun enabledSettings() = FakeSettingsRepository(
        initialSettings = AppResult.Success(ShipWingSettings(privacyLockEnabled = true)),
    )
}

private class MutableClock(
    var epochMillis: Long,
    private val zoneId: ZoneId = ZoneOffset.UTC,
) : Clock() {
    override fun getZone(): ZoneId = zoneId

    override fun withZone(zone: ZoneId): Clock = MutableClock(epochMillis, zone)

    override fun instant(): Instant = Instant.ofEpochMilli(epochMillis)
}
