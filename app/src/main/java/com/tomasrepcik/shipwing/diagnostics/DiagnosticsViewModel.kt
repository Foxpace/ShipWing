package com.tomasrepcik.shipwing.diagnostics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.platform.AppResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DiagnosticsViewModel(private val diagnostics: DiagnosticRepository) : ViewModel() {
    private val _state = MutableStateFlow(DiagnosticsUiState())
    val state = _state.asStateFlow()
    private val _effects = Channel<DiagnosticsEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private var observation: Job? = null

    fun onAction(action: DiagnosticsAction) {
        when (action) {
            DiagnosticsAction.BackClicked -> viewModelScope.launch { _effects.send(DiagnosticsEffect.NavigateBack) }
            DiagnosticsAction.ScreenOpened -> if (observation?.isActive != true) observeIssues()
            DiagnosticsAction.RetryClicked -> observeIssues()
            is DiagnosticsAction.IssueClicked -> _state.update { current ->
                current.copy(selectedIssue = current.issues.find { it.id == action.id })
            }
            DiagnosticsAction.DetailsDismissed -> _state.update { it.copy(selectedIssue = null) }
        }
    }

    private fun observeIssues() {
        observation?.cancel()
        _state.update { it.copy(isLoading = true, error = null) }
        observation = viewModelScope.launch {
            diagnostics.observeIssues().collect { localIssues ->
                when (localIssues) {
                    is AppResult.Success -> _state.update { current ->
                        current.copy(
                            isLoading = false,
                            issues = localIssues.value,
                            selectedIssue = localIssues.value.find { it.id == current.selectedIssue?.id },
                            error = null,
                        )
                    }
                    is AppResult.Failure -> _state.update { it.copy(isLoading = false, error = localIssues.error) }
                }
            }
        }
    }
}
