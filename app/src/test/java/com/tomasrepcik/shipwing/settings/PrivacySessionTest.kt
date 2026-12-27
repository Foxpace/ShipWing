package com.tomasrepcik.shipwing.settings

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.FakeSettingsRepository
import com.tomasrepcik.shipwing.testing.TestClock
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PrivacySessionTest {
    @Test
    fun `Given slow startup when backgrounded for ten minutes then foreground requires authentication`() = runTest {
        // GIVEN
        val settings = enabledSettings()
        val slowSettings = object : SettingsRepository by settings {
            override suspend fun settings(): AppResult<ShipWingSettings> {
                kotlinx.coroutines.yield()
                return settings.settings()
            }
        }
        val clock = TestClock(1_000L)
        val sut = PrivacySession(slowSettings, clock, backgroundScope)
        sut.start()
        sut.unlockAfterAuthentication()

        // WHEN
        sut.applicationEnteredBackground()
        clock.now = clock.now.plusMillis(PRIVACY_LOCK_TIMEOUT_MILLIS)
        sut.applicationEnteredForeground()
        runCurrent()

        // THEN
        assertEquals(1_000L, settings.recordedBackgroundedAt)
        assertTrue(sut.state.value.isLocked)
    }

    @Test
    fun `Given a stale persisted background time when started then the session restores locked state`() = runTest {
        // GIVEN
        val settings = enabledSettings(backgroundedAt = 1_000L)
        val clock = TestClock(1_000L + PRIVACY_LOCK_TIMEOUT_MILLIS)
        val sut = PrivacySession(settings, clock, backgroundScope)

        // WHEN
        sut.start()
        runCurrent()

        // THEN
        assertTrue(sut.state.value.isReady)
        assertTrue(sut.state.value.isLocked)
        assertEquals(1, settings.consumeBackgroundedCalls)
    }

    @Test
    fun `Given an enabled unlocked session when ten background minutes pass then foregrounding locks it`() = runTest {
        // GIVEN
        val settings = enabledSettings()
        val clock = TestClock(1_000L)
        val sut = PrivacySession(settings, clock, backgroundScope)
        sut.start()
        runCurrent()
        sut.applicationEnteredBackground()
        runCurrent()

        // WHEN
        clock.now = Instant.ofEpochMilli(1_000L + PRIVACY_LOCK_TIMEOUT_MILLIS)
        sut.applicationEnteredForeground()
        runCurrent()

        // THEN
        assertTrue(sut.state.value.isLocked)
        assertEquals(1_000L, settings.recordedBackgroundedAt)
        assertEquals(2, settings.consumeBackgroundedCalls)
    }

    @Test
    fun `Given less than ten background minutes when foregrounded then the session stays unlocked`() = runTest {
        // GIVEN
        val settings = enabledSettings()
        val clock = TestClock(1_000L)
        val sut = PrivacySession(settings, clock, backgroundScope)
        sut.start()
        runCurrent()
        sut.applicationEnteredBackground()
        runCurrent()

        // WHEN
        clock.now = Instant.ofEpochMilli(1_000L + PRIVACY_LOCK_TIMEOUT_MILLIS - 1L)
        sut.applicationEnteredForeground()
        runCurrent()

        // THEN
        assertFalse(sut.state.value.isLocked)
    }

    @Test
    fun `Given the clock moved backwards while backgrounded when foregrounded then the session fails closed`() =
        runTest {
            // GIVEN
            val settings = enabledSettings()
            val clock = TestClock(2_000L)
            val sut = PrivacySession(settings, clock, backgroundScope)
            sut.start()
            runCurrent()
            sut.applicationEnteredBackground()
            runCurrent()

            // WHEN
            clock.now = Instant.ofEpochMilli(1_000L)
            sut.applicationEnteredForeground()
            runCurrent()

            // THEN
            assertTrue(sut.state.value.isLocked)
        }

    @Test
    fun `Given a locked session when authentication succeeds then it unlocks`() = runTest {
        // GIVEN
        val settings = enabledSettings()
        val sut = PrivacySession(settings, TestClock(PRIVACY_LOCK_TIMEOUT_MILLIS), backgroundScope)
        sut.start()
        runCurrent()

        // WHEN
        sut.unlockAfterAuthentication()
        runCurrent()

        // THEN
        assertFalse(sut.state.value.isLocked)
    }

    @Test
    fun `Given authenticated privacy changes when submitted then the session owns their persistence and state`() =
        runTest {
            // GIVEN
            val settings = enabledSettings()
            val sut = PrivacySession(settings, TestClock(PRIVACY_LOCK_TIMEOUT_MILLIS), backgroundScope)
            sut.start()
            runCurrent()

            // WHEN
            val disableResult = sut.changePrivacyLockAfterAuthentication(false)
            val enableResult = sut.changePrivacyLockAfterAuthentication(true)
            runCurrent()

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
            val sut = PrivacySession(settings, TestClock(0L), backgroundScope)

            // WHEN
            sut.start()
            runCurrent()

            // THEN
            assertTrue(sut.state.value.isReady)
            assertTrue(sut.state.value.isLocked)
            assertEquals(error, sut.state.value.error)
        }

    @Test
    fun `Given background persistence fails when backgrounded then the session exposes the failure`() = runTest {
        // GIVEN
        val error = AppError(AppErrorCode.STORAGE, "timestamp unavailable")
        val settings = enabledSettings(write = AppResult.Failure(error))
        val sut = PrivacySession(settings, TestClock(1_000L), backgroundScope)
        sut.start()
        runCurrent()

        // WHEN
        sut.applicationEnteredBackground()
        runCurrent()

        // THEN
        assertEquals(error, sut.state.value.error)
    }

    @Test
    fun `Given repeated start calls when the session is already running then settings has one collector`() = runTest {
        // GIVEN
        val settings = enabledSettings()
        val sut = PrivacySession(settings, TestClock(0L), backgroundScope)

        // WHEN
        repeat(3) { sut.start() }
        runCurrent()

        // THEN
        assertEquals(1, settings.observeSettingsCalls)
        assertEquals(1, settings.consumeBackgroundedCalls)
    }

    @Test
    fun `Given a locked session when backgrounded and restarted then authentication is still required`() = runTest {
        // GIVEN
        val settings = enabledSettings()
        val clock = TestClock(PRIVACY_LOCK_TIMEOUT_MILLIS)
        val session = PrivacySession(settings, clock, backgroundScope)
        session.start()
        runCurrent()
        assertTrue(session.state.value.isLocked)

        // WHEN
        session.applicationEnteredBackground()
        runCurrent()
        val restarted = PrivacySession(settings, clock, backgroundScope)
        restarted.start()
        runCurrent()

        // THEN
        assertTrue(restarted.state.value.isLocked)
    }

    private fun enabledSettings(
        backgroundedAt: Long = 0L,
        write: AppResult<Unit> = AppResult.Success(Unit),
    ) = FakeSettingsRepository(
        backgroundedAt = backgroundedAt,
        recordBackgroundedResult = write,
        initialSettings = AppResult.Success(ShipWingSettings(privacyLockEnabled = true)),
    )
}
