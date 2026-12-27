package com.tomasrepcik.shipwing.introduction

import androidx.lifecycle.SavedStateHandle
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.settings.ShipWingSettings
import com.tomasrepcik.shipwing.testing.FakeSettingsRepository
import com.tomasrepcik.shipwing.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IntroductionViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val settings = FakeSettingsRepository()
    private val savedState = SavedStateHandle()
    private val sut by lazy { IntroductionViewModel(settings, savedState) }

    @Test
    fun `Given a first launch when finishing all four steps then the introduction is remembered`() =
        runTest(main.dispatcher) {
            // GIVEN
            assertEquals(IntroductionStep.PLAY_ACCESS, sut.state.value.step)

            // WHEN
            sut.onAction(IntroductionAction.Next)
            assertEquals(IntroductionStep.ICONS, sut.state.value.step)
            sut.onAction(IntroductionAction.Next)
            assertEquals(IntroductionStep.LANES, sut.state.value.step)
            sut.onAction(IntroductionAction.Next)
            assertEquals(IntroductionStep.OLDER_BUILDS, sut.state.value.step)
            sut.onAction(IntroductionAction.Next)
            runCurrent()

            // THEN
            assertTrue(sut.state.value.isClosed)
            assertEquals(AppResult.Success(ShipWingSettings(introductionSeen = true)), settings.settings())
        }

    @Test
    fun `Given a restored introduction when going back then the previous step opens without dismissal`() =
        runTest(main.dispatcher) {
            // GIVEN
            sut.onAction(IntroductionAction.Next)
            sut.onAction(IntroductionAction.Next)
            val restored = IntroductionViewModel(settings, savedState)

            // WHEN
            restored.onAction(IntroductionAction.Back)

            // THEN
            assertEquals(IntroductionStep.ICONS, restored.state.value.step)
            assertFalse(restored.state.value.isClosed)
            assertEquals(AppResult.Success(ShipWingSettings()), settings.settings())
        }

    @Test
    fun `Given a failed save when skipping again then the introduction closes after saving`() =
        runTest(main.dispatcher) {
            // GIVEN
            val error = AppError(AppErrorCode.STORAGE, "Unavailable")
            settings.settingsState.value = AppResult.Failure(error)
            sut.onAction(IntroductionAction.Close)
            runCurrent()
            assertEquals(error, sut.state.value.error)
            assertFalse(sut.state.value.isClosed)

            // WHEN
            settings.settingsState.value = AppResult.Success(ShipWingSettings())
            sut.onAction(IntroductionAction.Close)
            runCurrent()

            // THEN
            assertTrue(sut.state.value.isClosed)
            assertEquals(AppResult.Success(ShipWingSettings(introductionSeen = true)), settings.settings())
        }

    @Test
    fun `Given a replay when closing from the first step then settings are untouched`() =
        runTest(main.dispatcher) {
            // GIVEN
            savedState[REPLAY_INTRODUCTION] = true

            // WHEN
            sut.onAction(IntroductionAction.Back)
            runCurrent()

            // THEN
            assertTrue(sut.state.value.isClosed)
            assertEquals(AppResult.Success(ShipWingSettings()), settings.settings())
        }
}
