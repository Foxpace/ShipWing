package com.tomasrepcik.shipwing.feature.history.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.userMessage
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HistoryViewModel(
    private val history: HistoryRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = _state.asStateFlow()
    private var observationJob: Job? = null

    fun onAction(action: HistoryAction) {
        when (action) {
            HistoryAction.Started -> observe()
        }
    }

    private fun observe() {
        if (observationJob != null) return
        observationJob = viewModelScope.launch {
            history.observeHistory().collect { result ->
                when (result) {
                    is AppResult.Success -> _state.update { state ->
                        state.copy(isLoading = false, entries = result.value, error = null)
                    }
                    is AppResult.Failure -> _state.update { state ->
                        state.copy(isLoading = false, error = result.error, userMessage = result.error.userMessage())
                    }
                }
            }
        }
    }
}
