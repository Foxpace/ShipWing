package com.tomasrepcik.shipwing.feature.settings.presentation

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.ShipWingSettings
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsAction
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsEffect
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsViewModel
import com.tomasrepcik.shipwing.feature.settings.domain.usecase.PrivacySession
import com.tomasrepcik.shipwing.test.FakeSecureDataEraser
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var settings: FakeSettingsRepository
    private lateinit var sut: SettingsViewModel
    private lateinit var applicationScope: CoroutineScope

    @Before
    fun setUp() {
        settings = FakeSettingsRepository()
        applicationScope = CoroutineScope(SupervisorJob() + mainDispatcherRule.dispatcher)
        val privacySession = PrivacySession(
            settings,
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
            applicationScope,
        )
        sut = SettingsViewModel(settings, FakeSecureDataEraser(), privacySession)
    }

    @After
    fun tearDown() {
        applicationScope.cancel()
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
}
