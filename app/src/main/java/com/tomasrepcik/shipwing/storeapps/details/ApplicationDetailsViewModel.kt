package com.tomasrepcik.shipwing.storeapps.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.settings.SettingsRepository
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import com.tomasrepcik.shipwing.storeapps.icons.ObserveInstalledIconsUseCase
import com.tomasrepcik.shipwing.storeapps.manage.ManageStoreAppUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ApplicationDetailsViewModel(
    storeAppRepository: StoreAppRepository,
    private val settingsRepository: SettingsRepository,
    savedStateHandle: SavedStateHandle,
    private val manageApp: ManageStoreAppUseCase,
    observeIcons: ObserveInstalledIconsUseCase,
    private val observeBuildHistory: ObserveBuildHistoryUseCase,
) : ViewModel() {
    private val storeAppPackageId = StoreAppPackageId(
        AccountId(checkNotNull(savedStateHandle[ACCOUNT_ID_ARG])),
        checkNotNull(savedStateHandle[PACKAGE_ARG]),
    )
    private val _state = MutableStateFlow(ApplicationDetailsUiState(packageName = storeAppPackageId.packageName))
    val state: StateFlow<ApplicationDetailsUiState> = _state.asStateFlow()

    private val _effects = Channel<ApplicationDetailsEffect>(Channel.BUFFERED)
    val effects: Flow<ApplicationDetailsEffect> = _effects.receiveAsFlow()

    private val search = BuildSearch(storeAppRepository, storeAppPackageId, viewModelScope, _state)
    private val earlier = EarlierBuildSearch(observeBuildHistory, viewModelScope, _state)
    private var detailsObservationJob: Job? = null

    init {
        viewModelScope.launch {
            manageApp.operations.collect { operations ->
                _state.update { it.copy(installation = operations[storeAppPackageId]) }
            }
        }
        viewModelScope.launch {
            observeIcons(state.map { listOfNotNull(it.history.app) }).collect { icons ->
                _state.update { it.copy(icon = icons[storeAppPackageId]) }
            }
        }
    }

    fun onAction(action: ApplicationDetailsAction) {
        when (action) {
            is ApplicationDetailsAction.RemoveDownload -> removeDownload(action.buildId)
            is ApplicationDetailsAction.BuildSearch -> search.onAction(action)
            is ApplicationDetailsAction.TrackSelected -> selectTrack(action.track)
            ApplicationDetailsAction.CheckEarlierBuilds -> earlier.search()
            ApplicationDetailsAction.StopCheckingBuilds -> earlier.stop()
            is ApplicationDetailsAction.InstallClicked -> manageApp.install(action.build)
            is ApplicationDetailsAction.InstallationAnswered -> manageApp.answerInstallation(action.answer)
            is ApplicationDetailsAction.Uninstall -> handleUninstall(action)
            ApplicationDetailsAction.ScreenOpened -> observeApplicationDetails()
            ApplicationDetailsAction.RetryClicked -> retryDetailsObservation()
            ApplicationDetailsAction.BackClicked -> sendEffect(ApplicationDetailsEffect.NavigateBack)
        }
    }

    private fun removeDownload(buildId: StoreAppBuildId) {
        if (!_state.value.canRemoveDownload(buildId)) return
        _state.update { it.copy(removingDownloads = it.removingDownloads + buildId, error = null) }
        viewModelScope.launch {
            val removal = try {
                manageApp.removeDownload(buildId)
            } finally {
                _state.update { it.copy(removingDownloads = it.removingDownloads - buildId) }
            }
            if (removal is AppResult.Failure) showDetailsError(removal)
        }
    }

    private fun observeApplicationDetails() {
        if (detailsObservationJob?.isActive == true) return
        detailsObservationJob = viewModelScope.launch {
            observeBuildHistory(storeAppPackageId).collect { details ->
                when (details) {
                    is AppResult.Success -> showApplicationDetails(details.value)
                    is AppResult.Failure -> showDetailsError(details)
                }
            }
        }
    }

    private fun showApplicationDetails(history: BuildHistory) {
        _state.update { current ->
            current.copy(
                isLoading = false,
                history = history,
                foundBuild = current.foundBuild?.let(history::updatedBuild),
                error = null,
            )
        }
        earlier.onHistory(history)
    }

    private fun selectTrack(track: String) {
        viewModelScope.launch {
            when (val selection = settingsRepository.selectTrack(storeAppPackageId, track)) {
                is AppResult.Failure -> showDetailsError(selection)
                is AppResult.Success -> _state.update { it.copy(foundBuild = null) }
            }
        }
    }

    private fun handleUninstall(action: ApplicationDetailsAction.Uninstall) {
        val confirmed = action == ApplicationDetailsAction.UninstallConfirmed && state.value.confirmUninstall
        _state.update { it.copy(confirmUninstall = action == ApplicationDetailsAction.UninstallClicked) }
        if (confirmed) manageApp.uninstall(storeAppPackageId)
    }

    private fun retryDetailsObservation() {
        detailsObservationJob?.cancel()
        detailsObservationJob = null
        _state.update { currentState ->
            currentState.copy(isLoading = currentState.history.builds.isEmpty(), error = null)
        }
        observeApplicationDetails()
    }

    private fun showDetailsError(detailsFailure: AppResult.Failure) {
        detailsFailure.recordFailure("appDetails")
        _state.update { currentState ->
            currentState.copy(isLoading = false, error = detailsFailure.error)
        }
    }

    private fun sendEffect(effect: ApplicationDetailsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    companion object {
        const val ACCOUNT_ID_ARG = "accountId"
        const val PACKAGE_ARG = "packageName"
    }
}
