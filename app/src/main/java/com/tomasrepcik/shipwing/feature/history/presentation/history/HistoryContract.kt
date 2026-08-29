package com.tomasrepcik.shipwing.feature.history.presentation.history

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.model.InstallationAttempt

data class HistoryUiState(
    val isLoading: Boolean = true,
    val entries: List<InstallationAttempt> = emptyList(),
    val error: AppError? = null,
)

sealed interface HistoryAction {
    data object ScreenOpened : HistoryAction
    data object RetryClicked : HistoryAction
}
