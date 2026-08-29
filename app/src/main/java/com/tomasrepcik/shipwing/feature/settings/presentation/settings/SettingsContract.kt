package com.tomasrepcik.shipwing.feature.settings.presentation.settings

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.model.ShipWingSettings
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.NotificationStatus

data class SettingsUiState(
    val isLoading: Boolean = true,
    val settings: ShipWingSettings = ShipWingSettings(),
    val error: AppError? = null,
    val notice: UiText? = null,
)

sealed interface SettingsAction {
    data object ScreenOpened : SettingsAction
    data object RetryClicked : SettingsAction
    data object NoticeShown : SettingsAction
    data class PrivacyLockChangeRequested(val enabled: Boolean) : SettingsAction
    data class PrivacyLockChangeAuthenticated(val enabled: Boolean) : SettingsAction
    data object PrivacyLockChangeAuthenticationFailed : SettingsAction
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
    data class AuthenticatePrivacyLockChange(val enabled: Boolean) : SettingsEffect
    data object ConfirmEraseAll : SettingsEffect
    data object RestartAfterErase : SettingsEffect
}
