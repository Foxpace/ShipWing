package com.tomasrepcik.shipwing.diagnostics

import com.tomasrepcik.shipwing.platform.AppError

data class DiagnosticsUiState(
    val isLoading: Boolean = true,
    val issues: List<SavedDiagnosticIssue> = emptyList(),
    val selectedIssue: SavedDiagnosticIssue? = null,
    val error: AppError? = null,
)

sealed interface DiagnosticsAction {
    data object BackClicked : DiagnosticsAction
    data object ScreenOpened : DiagnosticsAction
    data object RetryClicked : DiagnosticsAction
    data class IssueClicked(val id: String) : DiagnosticsAction
    data object DetailsDismissed : DiagnosticsAction
}

sealed interface DiagnosticsEffect {
    data object NavigateBack : DiagnosticsEffect
}
