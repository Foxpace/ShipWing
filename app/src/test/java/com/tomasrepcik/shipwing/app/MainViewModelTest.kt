package com.tomasrepcik.shipwing.app

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.ShipWingSettings
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.feature.settings.domain.usecase.PRIVACY_LOCK_TIMEOUT_MILLIS
import com.tomasrepcik.shipwing.feature.settings.domain.usecase.PrivacySession
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent as advanceUntilIdle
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
    fun `Given privacy startup fails when started then the ViewModel maps the session error`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val error = AppError(AppErrorCode.STORAGE, "settings unavailable")
            val settings = FakeSettingsRepository(initialSettings = AppResult.Failure(error))
            val session = PrivacySession(settings, fixedClock(0L), backgroundScope)
            val sut = MainViewModel(session)

            // WHEN
            sut.onAction(MainAction.ApplicationCreated)
            advanceUntilIdle()

            // THEN
            assertTrue(sut.state.value.isReady)
            assertEquals(error, sut.state.value.error)
        }

    @Test
    fun `Given privacy and appearance state when started then the ViewModel maps the shared session`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val settings = FakeSettingsRepository(
                initialSettings = AppResult.Success(
                    ShipWingSettings(privacyLockEnabled = true, themeMode = ThemeMode.DARK),
                ),
            )
            settings.backgroundedResult = AppResult.Success(0L)
            val session = PrivacySession(settings, fixedClock(PRIVACY_LOCK_TIMEOUT_MILLIS), backgroundScope)
            val sut = MainViewModel(session)

            // WHEN
            sut.onAction(MainAction.ApplicationCreated)
            advanceUntilIdle()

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
                initialSettings = AppResult.Success(
                    ShipWingSettings(privacyLockEnabled = true, themeMode = ThemeMode.DARK),
                ),
            )
            settings.backgroundedResult = AppResult.Success(0L)
            val session = PrivacySession(settings, fixedClock(PRIVACY_LOCK_TIMEOUT_MILLIS), backgroundScope)
            val firstViewModel = MainViewModel(session)
            firstViewModel.onAction(MainAction.ApplicationCreated)
            advanceUntilIdle()

            // WHEN
            val recreatedViewModel = MainViewModel(session)
            recreatedViewModel.onAction(MainAction.ApplicationCreated)
            advanceUntilIdle()

            // THEN
            assertTrue(recreatedViewModel.state.value.isLocked)
            assertEquals(ThemeMode.DARK, recreatedViewModel.state.value.themeMode)
            assertEquals(1, settings.observeSettingsCalls)
            assertEquals(1, settings.consumeBackgroundedCalls)
        }

    private fun fixedClock(epochMillis: Long): Clock =
        Clock.fixed(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC)
}
