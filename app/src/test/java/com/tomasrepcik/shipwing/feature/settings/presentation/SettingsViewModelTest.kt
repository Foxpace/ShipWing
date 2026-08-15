package com.tomasrepcik.shipwing.feature.settings.presentation

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationNotificationPreferences
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.NotificationPreferences
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SecureDataEraser
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsAction
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun cellularAndThemeActionsPersistAndUpdateState() = runTest(dispatcher) {
        val settings = FakeSettings()
        val viewModel = SettingsViewModel(
            settings,
            object : SecureDataEraser {
                override suspend fun eraseAll(): AppResult<Unit> = AppResult.Success(Unit)
            },
        )

        viewModel.onAction(SettingsAction.Started)
        advanceUntilIdle()
        viewModel.onAction(SettingsAction.CellularMetadataChanged(false))
        viewModel.onAction(SettingsAction.ThemeModeChanged(ThemeMode.DARK))
        advanceUntilIdle()

        val savedSettings = viewModel.state.value.settings
        assertFalse(savedSettings.allowCellularMetadata)
        assertEquals(ThemeMode.DARK, savedSettings.themeMode)
    }

    private class FakeSettings : SettingsRepository {
        private val state = MutableStateFlow<AppResult<AppSettings>>(AppResult.Success(AppSettings()))

        override fun observeSettings(): Flow<AppResult<AppSettings>> = state
        override fun observeApplicationNotifications(
            identity: AppIdentity,
        ): Flow<AppResult<ApplicationNotificationPreferences>> = error("Not used")

        override suspend fun settings(): AppResult<AppSettings> = state.value
        override suspend fun setPrivacyLock(enabled: Boolean): AppResult<Unit> = error("Not used")
        override suspend fun setAllowCellularMetadata(enabled: Boolean): AppResult<Unit> {
            update { settings -> settings.copy(allowCellularMetadata = enabled) }
            return AppResult.Success(Unit)
        }

        override suspend fun setThemeMode(themeMode: ThemeMode): AppResult<Unit> {
            update { settings -> settings.copy(themeMode = themeMode) }
            return AppResult.Success(Unit)
        }

        override suspend fun consumePrivacyBackgroundedAt(): AppResult<Long?> = error("Not used")
        override suspend fun setPrivacyBackgroundedAt(epochMillis: Long): AppResult<Unit> = error("Not used")
        override suspend fun setTrackNotifications(trackType: TrackType, enabled: Boolean): AppResult<Unit> =
            error("Not used")

        override suspend fun setApplicationNotifications(
            identity: AppIdentity,
            preferences: NotificationPreferences?,
        ): AppResult<Unit> = error("Not used")

        override suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit> = error("Not used")

        private fun update(transform: (AppSettings) -> AppSettings) {
            val current = (state.value as AppResult.Success).value
            state.value = AppResult.Success(transform(current))
        }
    }
}
