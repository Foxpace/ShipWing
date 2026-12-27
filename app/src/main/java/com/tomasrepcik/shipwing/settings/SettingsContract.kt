package com.tomasrepcik.shipwing.settings

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.UserNotice

data class SettingsUiState(
    val isLoading: Boolean = true,
    val eraseState: EraseState = EraseState.IDLE,
    val settings: ShipWingSettings = ShipWingSettings(),
    val error: AppError? = null,
    val notice: UserNotice? = null,
)

enum class EraseState { IDLE, AWAITING_CONFIRMATION, ERASING }

sealed interface SettingsAction {
    sealed interface Change : SettingsAction
    sealed interface Open : SettingsAction
    data object BackClicked : SettingsAction
    data object OpenAccounts : Open
    data object OpenIntroduction : Open
    data object OpenPrivacyPolicy : Open
    data object PrivacyPolicyUnavailable : SettingsAction
    data object OpenDiagnostics : Open
    data object ScreenOpened : SettingsAction
    data object RetryClicked : SettingsAction
    data object NoticeShown : SettingsAction
    data class PrivacyLockChangeRequested(val enabled: Boolean) : Change
    data class PrivacyLockChangeAuthenticated(val enabled: Boolean) : Change
    data class PrivacyLockChangeAuthenticationFailed(val error: AppError) : Change
    data class CellularMetadataChanged(val enabled: Boolean) : Change
    data class ThemeModeChanged(val themeMode: ThemeMode) : Change
    data object EraseAllClicked : SettingsAction
    data object EraseAllConfirmed : SettingsAction
    data object EraseAllCancelled : SettingsAction
}

sealed interface SettingsEffect {
    sealed interface Navigation : SettingsEffect
    data object NavigateBack : Navigation
    data object NavigateToAccounts : Navigation
    data object NavigateToIntroduction : Navigation
    data object NavigateToDiagnostics : Navigation
    data class OpenPrivacyPolicy(val url: String) : SettingsEffect
    data class AuthenticatePrivacyLockChange(val enabled: Boolean) : SettingsEffect
    data object RestartAfterErase : SettingsEffect
}

internal fun SettingsAction.Open.destination(privacyPolicyUrl: String): SettingsEffect = when (this) {
    SettingsAction.OpenAccounts -> SettingsEffect.NavigateToAccounts
    SettingsAction.OpenIntroduction -> SettingsEffect.NavigateToIntroduction
    SettingsAction.OpenDiagnostics -> SettingsEffect.NavigateToDiagnostics
    SettingsAction.OpenPrivacyPolicy -> SettingsEffect.OpenPrivacyPolicy(privacyPolicyUrl)
}
