package com.tomasrepcik.shipwing.settings

import com.tomasrepcik.shipwing.testing.TestClock
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.FakeSecureDataEraser
import com.tomasrepcik.shipwing.testing.FakeSettingsRepository
import com.tomasrepcik.shipwing.testing.MainDispatcherRule
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val eraser = FakeSecureDataEraser()
    private val policyUrl = "https://example.invalid/privacy"
    private lateinit var settings: FakeSettingsRepository
    private lateinit var sut: SettingsViewModel
    private lateinit var applicationScope: CoroutineScope

    @Before
    fun setUp() {
        settings = FakeSettingsRepository()
        applicationScope = CoroutineScope(SupervisorJob() + mainDispatcherRule.dispatcher)
        val privacySession = PrivacySession(
            settings,
            TestClock(Instant.EPOCH),
            applicationScope,
        )
        sut = SettingsViewModel(settings, eraser, privacySession, policyUrl)
    }

    @After
    fun tearDown() {
        applicationScope.cancel()
    }

    @Test
    fun `Given a privacy policy when opened then the browser receives its URL`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val expected = SettingsEffect.OpenPrivacyPolicy(policyUrl)

            // WHEN
            sut.onAction(SettingsAction.OpenPrivacyPolicy)

            // THEN
            assertEquals(expected, sut.effects.first())
        }

    @Test
    fun `Given settings when cellular and theme change then state reflects both actions`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(SettingsAction.ScreenOpened)
            advanceUntilIdle()

            // WHEN
            sut.onAction(SettingsAction.CellularMetadataChanged(false))
            sut.onAction(SettingsAction.ThemeModeChanged(ThemeMode.DARK))
            advanceUntilIdle()

            // THEN
            val savedSettings = sut.state.value.settings
            assertFalse(savedSettings.allowCellularMetadata)
            assertEquals(ThemeMode.DARK, savedSettings.themeMode)
        }

    @Test
    fun `Given a privacy lock change when authentication has not succeeded then the setting is unchanged`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val expectedEffect = SettingsEffect.AuthenticatePrivacyLockChange(enabled = true)

            // WHEN
            sut.onAction(SettingsAction.PrivacyLockChangeRequested(enabled = true))

            // THEN
            assertEquals(expectedEffect, sut.effects.first())
            assertFalse(settings.currentSettings().privacyLockEnabled)
        }

    @Test
    fun `Given successful authentication when enabling the privacy lock then the setting is saved`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(SettingsAction.PrivacyLockChangeRequested(enabled = true))
            sut.effects.first()

            // WHEN
            sut.onAction(SettingsAction.PrivacyLockChangeAuthenticated(enabled = true))
            advanceUntilIdle()

            // THEN
            assertTrue(settings.currentSettings().privacyLockEnabled)
        }

    @Test
    fun `Given an enabled privacy lock when disabling is requested then authentication is required first`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            settings.settingsState.value = AppResult.Success(
                ShipWingSettings(privacyLockEnabled = true),
            )
            val expectedEffect = SettingsEffect.AuthenticatePrivacyLockChange(enabled = false)

            // WHEN
            sut.onAction(SettingsAction.PrivacyLockChangeRequested(enabled = false))

            // THEN
            assertEquals(expectedEffect, sut.effects.first())
            assertTrue(settings.currentSettings().privacyLockEnabled)
        }

    @Test
    fun `Given successful authentication when disabling the privacy lock then the setting is saved`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            settings.settingsState.value = AppResult.Success(
                ShipWingSettings(privacyLockEnabled = true),
            )
            sut.onAction(SettingsAction.PrivacyLockChangeRequested(enabled = false))
            sut.effects.first()

            // WHEN
            sut.onAction(SettingsAction.PrivacyLockChangeAuthenticated(enabled = false))
            advanceUntilIdle()

            // THEN
            assertFalse(settings.currentSettings().privacyLockEnabled)
        }

    @Test
    fun `Given no pending authenticated change when success is reported then the setting is unchanged`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN

            // WHEN
            sut.onAction(SettingsAction.PrivacyLockChangeAuthenticated(enabled = true))
            advanceUntilIdle()

            // THEN
            assertFalse(settings.currentSettings().privacyLockEnabled)
        }

    private fun FakeSettingsRepository.currentSettings(): ShipWingSettings =
        (settingsState.value as AppResult.Success<ShipWingSettings>).value

    @Test
    fun `Given a cancelled erase when a stale confirmation arrives then no data is erased`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(SettingsAction.EraseAllClicked)
            assertEquals(EraseState.AWAITING_CONFIRMATION, sut.state.value.eraseState)
            sut.onAction(SettingsAction.EraseAllCancelled)

            // WHEN
            sut.onAction(SettingsAction.EraseAllConfirmed)
            advanceUntilIdle()

            // THEN
            assertEquals(EraseState.IDLE, sut.state.value.eraseState)
            assertEquals(0, eraser.eraseCalls)
        }

    @Test
    fun `Given an erase dialog when confirmed twice then only one erase starts and the app restarts`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(SettingsAction.EraseAllClicked)

            // WHEN
            sut.onAction(SettingsAction.EraseAllConfirmed)
            sut.onAction(SettingsAction.EraseAllConfirmed)
            advanceUntilIdle()

            // THEN
            assertEquals(EraseState.ERASING, sut.state.value.eraseState)
            assertEquals(1, eraser.eraseCalls)
            assertEquals(SettingsEffect.RestartAfterErase, sut.effects.first())
        }

    @Test
    fun `Given a failed erase when trying again then confirmation is required again`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            eraser.eraseResult = AppResult.Failure(AppError(AppErrorCode.STORAGE, "erase failed"))
            sut.onAction(SettingsAction.EraseAllClicked)
            sut.onAction(SettingsAction.EraseAllConfirmed)
            advanceUntilIdle()

            // WHEN
            sut.onAction(SettingsAction.EraseAllClicked)

            // THEN
            assertTrue(sut.state.value.notice != null)
            assertEquals(EraseState.AWAITING_CONFIRMATION, sut.state.value.eraseState)
            assertEquals(1, eraser.eraseCalls)
        }
}
