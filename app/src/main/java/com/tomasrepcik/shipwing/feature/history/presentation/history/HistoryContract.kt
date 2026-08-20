package com.tomasrepcik.shipwing.feature.history.presentation.history

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.model.InstallationHistory

data class HistoryUiState(
    val isLoading: Boolean = true,
    val entries: List<InstallationHistory> = emptyList(),
    val error: AppError? = null,
    val userMessage: UiText? = null,
)

sealed interface HistoryAction {
    data object Started : HistoryAction
}

sealed interface HistoryEffect
