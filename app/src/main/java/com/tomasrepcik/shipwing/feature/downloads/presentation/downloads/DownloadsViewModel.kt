package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.uiText
import com.tomasrepcik.shipwing.core.common.userMessage
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DownloadsViewModel(
    private val downloads: DownloadRepository,
    private val installation: InstallationRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(DownloadsUiState())
    val state: StateFlow<DownloadsUiState> = _state.asStateFlow()
    private val _effects = Channel<DownloadsEffect>(Channel.BUFFERED)
    val effects: Flow<DownloadsEffect> = _effects.receiveAsFlow()
    private var observationJob: Job? = null

    fun onAction(action: DownloadsAction) {
        when (action) {
            DownloadsAction.Started -> observe()
            is DownloadsAction.DeleteClicked -> delete(action.id)
            is DownloadsAction.InstallClicked -> install(action.id)
            DownloadsAction.DowngradeConfirmed -> confirmDowngrade()
            DownloadsAction.DowngradeCancelled -> _state.update { state ->
                state.copy(pendingDowngradeId = null)
            }
        }
    }

    private fun observe() {
        if (observationJob != null) return
        observationJob = viewModelScope.launch {
            launch {
                downloads.observeStorageBytes().collect { bytes ->
                    _state.update { state -> state.copy(storageBytes = bytes) }
                }
            }
            downloads.observeDownloads().collect { result ->
                when (result) {
                    is AppResult.Success -> _state.update { state ->
                        state.copy(isLoading = false, downloads = result.value, error = null)
                    }
                    is AppResult.Failure -> _state.update { state ->
                        state.copy(isLoading = false, error = result.error, userMessage = result.error.userMessage())
                    }
                }
            }
        }
    }

    private fun delete(id: String) {
        viewModelScope.launch {
            if (downloads.delete(id) is AppResult.Failure) {
                _effects.send(DownloadsEffect.ShowMessage(uiText(R.string.download_delete_failed)))
            }
        }
    }

    private fun install(id: String) {
        viewModelScope.launch {
            when (val result = installation.enqueue(id)) {
                is AppResult.Success -> _effects.send(
                    DownloadsEffect.ShowMessage(uiText(R.string.download_installation_queued)),
                )
                is AppResult.Failure -> if (result.error.context["downgradeConfirmationRequired"] == "true") {
                    _state.update { state -> state.copy(pendingDowngradeId = id) }
                } else {
                    _effects.send(DownloadsEffect.ShowMessage(result.error.userMessage()))
                }
            }
        }
    }

    private fun confirmDowngrade() {
        val id = _state.value.pendingDowngradeId ?: return
        _state.update { state -> state.copy(pendingDowngradeId = null) }
        viewModelScope.launch {
            when (val result = installation.enqueueConfirmedDowngrade(id)) {
                is AppResult.Success -> _effects.send(
                    DownloadsEffect.ShowMessage(uiText(R.string.download_downgrade_queued)),
                )
                is AppResult.Failure -> _effects.send(DownloadsEffect.ShowMessage(result.error.userMessage()))
            }
        }
    }
}
