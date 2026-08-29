package com.tomasrepcik.shipwing.app

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.model.ThemeMode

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
