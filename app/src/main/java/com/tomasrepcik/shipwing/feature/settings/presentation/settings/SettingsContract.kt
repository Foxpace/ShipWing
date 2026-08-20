package com.tomasrepcik.shipwing.feature.settings.presentation.settings

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.NotificationStatus

data class SettingsUiState(
    val isLoading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val error: AppError? = null,
    val userMessage: UiText? = null,
)

sealed interface SettingsAction {
    data object Started : SettingsAction
    data class PrivacyLockChanged(val enabled: Boolean) : SettingsAction
    data class CellularMetadataChanged(val enabled: Boolean) : SettingsAction
    data class ThemeModeChanged(val themeMode: ThemeMode) : SettingsAction
    data class TrackNotificationsChanged(
        val trackType: TrackType,
        val status: NotificationStatus,
    ) : SettingsAction
    data object EraseAllClicked : SettingsAction
    data object EraseAllConfirmed : SettingsAction
    data object EraseAllCancelled : SettingsAction
}

sealed interface SettingsEffect {
    data object ConfirmEraseAll : SettingsEffect
    data object RestartAfterErase : SettingsEffect
    data class ShowMessage(val message: UiText) : SettingsEffect
}
