package com.tomasrepcik.shipwing.feature.applications.presentation.build

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.feature.applications.domain.repository.StoreAppRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BuildDetailsViewModel(
    private val storeAppRepository: StoreAppRepository,
    private val downloadRepository: DownloadRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val storeAppPackageId = StoreAppPackageId(
        AccountId(checkNotNull(savedStateHandle[ACCOUNT_ID_ARG])),
        checkNotNull(savedStateHandle[PACKAGE_ARG]),
    )
    private val requestedVersionCode = checkNotNull(savedStateHandle.get<String>(VERSION_ARG)).toLong()
    private val _state = MutableStateFlow(BuildDetailsUiState())
    val state: StateFlow<BuildDetailsUiState> = _state.asStateFlow()
    private val _effects = Channel<BuildDetailsEffect>(Channel.BUFFERED)
    val effects: Flow<BuildDetailsEffect> = _effects.receiveAsFlow()
    private var buildLoadJob: Job? = null

    fun onAction(action: BuildDetailsAction) {
        when (action) {
            BuildDetailsAction.ScreenOpened -> loadRequestedBuild()
            BuildDetailsAction.RetryClicked -> retryBuildLoad()
            BuildDetailsAction.BackClicked -> sendEffect(BuildDetailsEffect.NavigateBack)
            BuildDetailsAction.DownloadClicked -> downloadBuild(isCellularDownloadApproved = false)
            BuildDetailsAction.CellularDownloadConfirmed -> downloadBuild(isCellularDownloadApproved = true)
            BuildDetailsAction.CellularDownloadCancelled -> _state.update { currentState ->
                currentState.copy(showCellularConfirmation = false)
            }
        }
    }

    private fun loadRequestedBuild() {
        if (buildLoadJob?.isActive == true || !_state.value.isLoading) return
        buildLoadJob = viewModelScope.launch {
            loadStoreAppBuild()
        }
    }

    private suspend fun loadStoreAppBuild() {
        val currentBuild = _state.value.build
        if (currentBuild != null && currentBuild.apkDownloadUrls.isEmpty()) {
            loadDownloadableApkSet()
            return
        }

        when (
            val localBuildLookupResult = storeAppRepository.lookupStoreAppBuild(
                storeAppPackageId,
                requestedVersionCode,
            )
        ) {
            is AppResult.Success -> showLocalBuild(localBuildLookupResult.value)
            is AppResult.Failure -> showBuildError(localBuildLookupResult)
        }
    }

    private suspend fun showLocalBuild(localStoreAppBuild: StoreAppBuild?) {
        when {
            localStoreAppBuild == null -> _state.update { currentState ->
                currentState.copy(
                    isLoading = false,
                    error = AppError(
                        code = AppErrorCode.NOT_FOUND,
                        diagnosticMessage = "Requested build is unavailable",
                    ),
                )
            }
            localStoreAppBuild.apkDownloadUrls.isEmpty() -> loadDownloadableApkSet()
            else -> _state.update { currentState ->
                currentState.copy(isLoading = false, build = localStoreAppBuild, error = null)
            }
        }
    }

    private fun retryBuildLoad() {
        buildLoadJob?.cancel()
        buildLoadJob = null

        _state.update { currentState ->
            currentState.copy(isLoading = true, error = null)
        }

        loadRequestedBuild()
    }

    private suspend fun loadDownloadableApkSet() {
        when (
            val downloadableApkSetResult = storeAppRepository.resolveDownloadableApkSet(
                storeAppPackageId,
                requestedVersionCode,
            )
        ) {
            is AppResult.Success -> _state.update { currentState ->
                currentState.copy(isLoading = false, build = downloadableApkSetResult.value, error = null)
            }
            is AppResult.Failure -> {
                val localBuildLookupResult = storeAppRepository.lookupStoreAppBuild(
                    storeAppPackageId,
                    requestedVersionCode,
                )

                if (localBuildLookupResult is AppResult.Success && localBuildLookupResult.value != null) {
                    _state.update { currentState ->
                        currentState.copy(
                            isLoading = false,
                            build = localBuildLookupResult.value,
                            error = downloadableApkSetResult.error,
                        )
                    }
                } else {
                    showBuildError(downloadableApkSetResult)
                }
            }
        }
    }

    private fun downloadBuild(isCellularDownloadApproved: Boolean) {
        val buildToDownload = _state.value.build ?: return
        if (buildToDownload.apkDownloadUrls.isEmpty()) {
            retryBuildLoad()
            return
        }
        if (_state.value.isDownloading) return

        viewModelScope.launch {
            _state.update { currentState ->
                currentState.copy(isDownloading = true, showCellularConfirmation = false)
            }

            handleDownloadResult(
                downloadRepository.downloadBuild(buildToDownload, isCellularDownloadApproved),
            )
        }
    }

    private suspend fun handleDownloadResult(downloadResult: AppResult<String>) {
        when (downloadResult) {
            is AppResult.Success -> {
                _state.update { currentState -> currentState.copy(isDownloading = false, error = null) }

                _effects.send(BuildDetailsEffect.NavigateToDownloads)
            }
            is AppResult.Failure -> showDownloadFailure(downloadResult)
        }
    }

    private fun showDownloadFailure(downloadFailure: AppResult.Failure) {
        val requiresCellularConfirmation = downloadFailure.error.context["cellularApprovalRequired"] == "true"
        _state.update { currentState ->
            currentState.copy(
                isDownloading = false,
                showCellularConfirmation = requiresCellularConfirmation,
                error = if (requiresCellularConfirmation) null else downloadFailure.error,
            )
        }
    }

    private fun showBuildError(buildFailure: AppResult.Failure) {
        _state.update { currentState ->
            currentState.copy(isLoading = false, error = buildFailure.error)
        }
    }

    private fun sendEffect(effect: BuildDetailsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    companion object {
        const val ACCOUNT_ID_ARG = "accountId"
        const val PACKAGE_ARG = "packageName"
        const val VERSION_ARG = "versionCode"
    }
}
