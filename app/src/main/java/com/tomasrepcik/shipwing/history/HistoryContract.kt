package com.tomasrepcik.shipwing.history

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.history.InstallationAttempt

data class HistoryUiState(
    val isLoading: Boolean = true,
    val entries: List<InstallationAttempt> = emptyList(),
    val error: AppError? = null,
)

sealed interface HistoryAction {
    data object ScreenOpened : HistoryAction
    data object RetryClicked : HistoryAction
}
