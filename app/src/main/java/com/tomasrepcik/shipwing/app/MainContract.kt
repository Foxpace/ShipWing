package com.tomasrepcik.shipwing.app

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.settings.ThemeMode

data class MainUiState(
    val showIntroduction: Boolean = false,
    val isReady: Boolean = false,
    val isPrivacyLockEnabled: Boolean = false,
    val isLocked: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val error: AppError? = null,
) {
    val protectWindow: Boolean get() = !isReady || error != null || isLocked
}

sealed interface MainAction {
    data object ApplicationCreated : MainAction
    data object ApplicationEnteredForeground : MainAction
    data object ApplicationEnteredBackground : MainAction
    data class PrivacyAuthenticationFailed(val error: AppError) : MainAction
    data object PrivacyAuthenticationSucceeded : MainAction
}
