package com.tomasrepcik.shipwing.app

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.settings.ThemeMode

data class MainUiState(
    val isReady: Boolean = false,
    val isPrivacyLockEnabled: Boolean = false,
    val isLocked: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val error: AppError? = null,
)

sealed interface MainAction {
    data object ApplicationCreated : MainAction
    data object ApplicationEnteredForeground : MainAction
    data object ApplicationEnteredBackground : MainAction
    data object PrivacyAuthenticationSucceeded : MainAction
}
