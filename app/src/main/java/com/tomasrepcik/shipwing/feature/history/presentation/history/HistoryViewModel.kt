package com.tomasrepcik.shipwing.feature.history.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HistoryViewModel(
    private val historyRepository: HistoryRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = _state.asStateFlow()
    private var historyObservationJob: Job? = null

    fun onAction(action: HistoryAction) {
        when (action) {
            HistoryAction.ScreenOpened -> observeInstallationHistory()
            HistoryAction.RetryClicked -> retryObservation()
        }
    }

    private fun observeInstallationHistory() {
        if (historyObservationJob?.isActive == true) return
        historyObservationJob = viewModelScope.launch {
            historyRepository.observeHistory().collect { historyObservationResult ->
                when (historyObservationResult) {
                    is AppResult.Success -> _state.update { currentState ->
                        currentState.copy(
                            isLoading = false,
                            entries = historyObservationResult.value,
                            error = null,
                        )
                    }
                    is AppResult.Failure -> _state.update { currentState ->
                        currentState.copy(isLoading = false, error = historyObservationResult.error)
                    }
                }
            }
        }
    }

    private fun retryObservation() {
        historyObservationJob?.cancel()
        historyObservationJob = null

        _state.update { currentState ->
            currentState.copy(isLoading = currentState.entries.isEmpty(), error = null)
        }

        observeInstallationHistory()
    }
}
