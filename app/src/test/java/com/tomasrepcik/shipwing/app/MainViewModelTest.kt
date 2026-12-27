package com.tomasrepcik.shipwing.app

import com.tomasrepcik.shipwing.testing.TestClock
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.settings.ShipWingSettings
import com.tomasrepcik.shipwing.settings.ThemeMode
import com.tomasrepcik.shipwing.settings.PRIVACY_LOCK_TIMEOUT_MILLIS
import com.tomasrepcik.shipwing.settings.PrivacySession
import com.tomasrepcik.shipwing.testing.FakeSettingsRepository
import com.tomasrepcik.shipwing.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `Given a new installation when the introduction is dismissed then the home screen stays available`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val settings = FakeSettingsRepository()
            val session = PrivacySession(settings, TestClock(0L), backgroundScope)
            val sut = MainViewModel(session)
            sut.onAction(MainAction.ApplicationCreated)
            runCurrent()
            assertTrue(sut.state.value.showIntroduction)

            // WHEN
            settings.markIntroductionSeen()
            runCurrent()

            // THEN
            assertEquals(false, sut.state.value.showIntroduction)
        }

    @Test
    fun `Given privacy startup fails when started then the ViewModel maps the session error`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val error = AppError(AppErrorCode.STORAGE, "settings unavailable")
            val settings = FakeSettingsRepository(initialSettings = AppResult.Failure(error))
            val session = PrivacySession(settings, TestClock(0L), backgroundScope)
            val sut = MainViewModel(session)

            // WHEN
            sut.onAction(MainAction.ApplicationCreated)
            runCurrent()

            // THEN
            assertTrue(sut.state.value.isReady)
            assertEquals(error, sut.state.value.error)
            assertTrue(sut.state.value.protectWindow)
        }

    @Test
    fun `Given privacy and appearance state when started then the ViewModel maps the shared session`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val settings = FakeSettingsRepository(
                backgroundedAt = 0L,
                initialSettings = AppResult.Success(
                    ShipWingSettings(privacyLockEnabled = true, themeMode = ThemeMode.DARK),
                ),
            )
            val session = PrivacySession(settings, TestClock(PRIVACY_LOCK_TIMEOUT_MILLIS), backgroundScope)
            val sut = MainViewModel(session)

            // WHEN
            sut.onAction(MainAction.ApplicationCreated)
            runCurrent()

            // THEN
            assertTrue(sut.state.value.isReady)
            assertTrue(sut.state.value.isLocked)
            assertTrue(sut.state.value.isPrivacyLockEnabled)
            assertEquals(ThemeMode.DARK, sut.state.value.themeMode)
        }

    @Test
    fun `Given an existing privacy session when the ViewModel is recreated then shared state is not reset`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val settings = FakeSettingsRepository(
                backgroundedAt = 0L,
                initialSettings = AppResult.Success(
                    ShipWingSettings(privacyLockEnabled = true, themeMode = ThemeMode.DARK),
                ),
            )
            val session = PrivacySession(settings, TestClock(PRIVACY_LOCK_TIMEOUT_MILLIS), backgroundScope)
            val firstViewModel = MainViewModel(session)
            firstViewModel.onAction(MainAction.ApplicationCreated)
            runCurrent()

            // WHEN
            val recreatedViewModel = MainViewModel(session)
            recreatedViewModel.onAction(MainAction.ApplicationCreated)
            runCurrent()

            // THEN
            assertTrue(recreatedViewModel.state.value.isLocked)
            assertEquals(ThemeMode.DARK, recreatedViewModel.state.value.themeMode)
            assertEquals(1, settings.observeSettingsCalls)
            assertEquals(1, settings.consumeBackgroundedCalls)
        }

    @Test
    fun `Given a locked window when authentication fails then the preview stays protected`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val locked = ShipWingSettings(privacyLockEnabled = true)
            val settings = FakeSettingsRepository(initialSettings = AppResult.Success(locked), backgroundedAt = 0L)
            val session = PrivacySession(settings, TestClock(PRIVACY_LOCK_TIMEOUT_MILLIS), backgroundScope)
            val sut = MainViewModel(session)
            sut.onAction(MainAction.ApplicationCreated)
            runCurrent()

            // WHEN
            val denied = AppError(AppErrorCode.UNAUTHORIZED, "denied")
            sut.onAction(MainAction.PrivacyAuthenticationFailed(denied))
            runCurrent()

            // THEN
            assertTrue(sut.state.value.isLocked)
            assertTrue(sut.state.value.protectWindow)
        }
}
