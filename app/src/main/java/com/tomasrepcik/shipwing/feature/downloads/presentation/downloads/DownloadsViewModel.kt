package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.createUiText
import com.tomasrepcik.shipwing.core.common.toUserMessage
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.usecase.InstallDownloadedBuildResult
import com.tomasrepcik.shipwing.feature.downloads.domain.usecase.InstallDownloadedBuildUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DownloadsViewModel(
    private val downloadRepository: DownloadRepository,
    private val installDownloadedBuildUseCase: InstallDownloadedBuildUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(DownloadsUiState())
    val state: StateFlow<DownloadsUiState> = _state.asStateFlow()
    private var downloadObservationJob: Job? = null

    fun onAction(action: DownloadsAction) {
        when (action) {
            DownloadsAction.ScreenOpened -> observeDownloads()
            DownloadsAction.RetryClicked -> retryDownloadObservation()
            DownloadsAction.NoticeShown -> _state.update { currentState -> currentState.copy(notice = null) }
            is DownloadsAction.CancelClicked -> cancelDownload(action.downloadId)
            is DownloadsAction.DeleteClicked -> deleteDownload(action.downloadId)
            is DownloadsAction.InstallClicked -> installDownload(action.downloadId)
            DownloadsAction.DowngradeConfirmed -> confirmOlderBuildInstallation()
            DownloadsAction.DowngradeCancelled -> _state.update { currentState ->
                currentState.copy(pendingDowngradeId = null)
            }
        }
    }

    private fun cancelDownload(downloadId: String) {
        viewModelScope.launch {
            if (downloadRepository.cancel(downloadId) is AppResult.Failure) {
                showNotice(createUiText(R.string.download_delete_failed))
            }
        }
    }

    private fun observeDownloads() {
        if (downloadObservationJob?.isActive == true) return
        downloadObservationJob = viewModelScope.launch {
            launch {
                downloadRepository.observeStorageBytes().collect { storedApkBytes ->
                    _state.update { currentState -> currentState.copy(storageBytes = storedApkBytes) }
                }
            }

            downloadRepository.observeDownloads().collect { downloadObservationResult ->
                when (downloadObservationResult) {
                    is AppResult.Success -> _state.update { currentState ->
                        currentState.copy(
                            isLoading = false,
                            downloads = downloadObservationResult.value,
                            error = null,
                        )
                    }
                    is AppResult.Failure -> _state.update { currentState ->
                        currentState.copy(isLoading = false, error = downloadObservationResult.error)
                    }
                }
            }
        }
    }

    private fun retryDownloadObservation() {
        downloadObservationJob?.cancel()
        downloadObservationJob = null

        _state.update { currentState ->
            currentState.copy(isLoading = currentState.downloads.isEmpty(), error = null)
        }

        observeDownloads()
    }

    private fun deleteDownload(downloadId: String) {
        viewModelScope.launch {
            if (downloadRepository.delete(downloadId) is AppResult.Failure) {
                showNotice(createUiText(R.string.download_delete_failed))
            }
        }
    }

    private fun installDownload(downloadId: String) {
        viewModelScope.launch {
            when (val result = installDownloadedBuildUseCase.install(downloadId)) {
                is AppResult.Success -> when (result.value) {
                    InstallDownloadedBuildResult.STARTED ->
                        showNotice(createUiText(R.string.download_installation_queued))
                    InstallDownloadedBuildResult.REQUIRES_OLDER_BUILD_CONFIRMATION ->
                        _state.update { currentState ->
                            currentState.copy(pendingDowngradeId = downloadId)
                        }
                }
                is AppResult.Failure -> showNotice(result.error.toUserMessage())
            }
        }
    }

    private fun confirmOlderBuildInstallation() {
        val downloadId = _state.value.pendingDowngradeId ?: return

        _state.update { currentState -> currentState.copy(pendingDowngradeId = null) }

        viewModelScope.launch {
            when (val result = installDownloadedBuildUseCase.installOlderBuild(downloadId)) {
                is AppResult.Success -> showNotice(createUiText(R.string.download_downgrade_queued))
                is AppResult.Failure -> showNotice(result.error.toUserMessage())
            }
        }
    }

    private fun showNotice(message: com.tomasrepcik.shipwing.core.common.UiText) {
        _state.update { currentState -> currentState.copy(notice = message) }
    }
}
