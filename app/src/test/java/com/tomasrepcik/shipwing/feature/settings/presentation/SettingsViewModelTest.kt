package com.tomasrepcik.shipwing.feature.settings.presentation

import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsAction
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsViewModel
import com.tomasrepcik.shipwing.test.FakeSecureDataEraser
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var settings: FakeSettingsRepository
    private lateinit var sut: SettingsViewModel

    @Before
    fun setUp() {
        settings = FakeSettingsRepository()
        sut = SettingsViewModel(settings, FakeSecureDataEraser())
    }

    @Test
    fun `Given settings when cellular and theme change then state reflects both actions`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(SettingsAction.Started)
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
}
