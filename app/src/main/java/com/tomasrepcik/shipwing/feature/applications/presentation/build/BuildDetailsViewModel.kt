package com.tomasrepcik.shipwing.feature.applications.presentation.build

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.uiText
import com.tomasrepcik.shipwing.core.common.userMessage
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.feature.applications.domain.repository.CatalogRepository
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
    private val catalog: CatalogRepository,
    private val downloads: DownloadRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val identity = AppIdentity(
        AccountId(checkNotNull(savedStateHandle[ACCOUNT_ID_ARG])),
        checkNotNull(savedStateHandle[PACKAGE_ARG]),
    )
    private val versionCode = checkNotNull(savedStateHandle.get<String>(VERSION_ARG)).toLong()
    private val _state = MutableStateFlow(BuildDetailsUiState())
    val state: StateFlow<BuildDetailsUiState> = _state.asStateFlow()
    private val _effects = Channel<BuildDetailsEffect>(Channel.BUFFERED)
    val effects: Flow<BuildDetailsEffect> = _effects.receiveAsFlow()
    private var loadJob: Job? = null

    fun onAction(action: BuildDetailsAction) {
        when (action) {
            BuildDetailsAction.Started -> load()
            BuildDetailsAction.BackClicked -> sendEffect(BuildDetailsEffect.NavigateBack)
            BuildDetailsAction.DownloadClicked -> requestDownload(cellularApproved = false)
            BuildDetailsAction.CellularDownloadConfirmed -> requestDownload(cellularApproved = true)
            BuildDetailsAction.CellularDownloadCancelled -> _state.update { state ->
                state.copy(showCellularConfirmation = false)
            }
        }
    }

    private fun load() {
        if (loadJob != null || !_state.value.isLoading || _state.value.build != null) return
        loadJob = viewModelScope.launch {
            when (val cached = catalog.lookupVersion(identity, versionCode)) {
                is AppResult.Success -> {
                    val build = cached.value
                    if (build == null) {
                        _state.update { state ->
                            state.copy(isLoading = false, userMessage = uiText(R.string.build_unavailable_title))
                        }
                    } else if (build.artifactUrls.isEmpty()) {
                        resolveArtifacts()
                    } else {
                        _state.update { state -> state.copy(isLoading = false, build = build) }
                    }
                }
                is AppResult.Failure -> showError(cached)
            }
        }
    }

    private suspend fun resolveArtifacts() {
        when (val result = catalog.resolveArtifacts(identity, versionCode)) {
            is AppResult.Success -> _state.update { state -> state.copy(isLoading = false, build = result.value) }
            is AppResult.Failure -> {
                val persisted = catalog.lookupVersion(identity, versionCode)
                if (persisted is AppResult.Success && persisted.value != null) {
                    _state.update { state ->
                        state.copy(
                            isLoading = false,
                            build = persisted.value,
                            error = result.error,
                            userMessage = null,
                        )
                    }
                } else {
                    showError(result)
                }
            }
        }
    }

    private fun requestDownload(cellularApproved: Boolean) {
        val build = _state.value.build ?: return
        if (_state.value.isDownloading) return
        viewModelScope.launch {
            _state.update { state -> state.copy(isDownloading = true, showCellularConfirmation = false) }
            handleDownloadResult(downloads.enqueueBuildDownload(build, cellularApproved))
        }
    }

    private suspend fun handleDownloadResult(result: AppResult<String>) {
        when (result) {
            is AppResult.Success -> {
                _state.update { state -> state.copy(isDownloading = false) }
                _effects.send(BuildDetailsEffect.NavigateToDownloads)
            }
            is AppResult.Failure -> updateDownloadFailure(result)
        }
    }

    private fun updateDownloadFailure(result: AppResult.Failure) {
        val cellular = result.error.context["cellularApprovalRequired"] == "true"
        _state.update { state ->
            state.copy(
                isDownloading = false,
                showCellularConfirmation = cellular,
                error = if (cellular) null else result.error,
                userMessage = if (cellular) null else result.error.userMessage(),
            )
        }
    }

    private fun showError(result: AppResult.Failure) {
        _state.update { state ->
            state.copy(isLoading = false, error = result.error, userMessage = result.error.userMessage())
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
