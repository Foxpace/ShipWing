package com.tomasrepcik.shipwing.storeapps.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.createUiText
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.toUserNotice
import com.tomasrepcik.shipwing.storeapps.InstalledAppsRepository
import com.tomasrepcik.shipwing.storeapps.icons.ObserveInstalledIconsUseCase
import com.tomasrepcik.shipwing.storeapps.manage.ManageStoreAppUseCase
import com.tomasrepcik.shipwing.storeapps.refresh.RefreshStoreAppsUseCase
import com.tomasrepcik.shipwing.storeapps.refresh.StoreAppRefreshSummary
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

class ApplicationsViewModel(
    private val observeApplications: ObserveApplicationsUseCase,
    private val refreshApps: RefreshStoreAppsUseCase,
    private val manageApp: ManageStoreAppUseCase,
    observeIcons: ObserveInstalledIconsUseCase,
    private val installedApps: InstalledAppsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ApplicationsUiState())
    val state: StateFlow<ApplicationsUiState> = _state.asStateFlow()

    private val _effects = Channel<ApplicationsEffect>(Channel.BUFFERED)
    val effects: Flow<ApplicationsEffect> = _effects.receiveAsFlow()
    private var storeAppObservationJob: Job? = null
    private var storeAppRefreshJob: Job? = null

    init {
        viewModelScope.launch {
            manageApp.operations.collect { operations ->
                _state.update { it.copy(installations = operations) }
            }
        }
        viewModelScope.launch {
            observeIcons(state.map { it.applications }).collect { icons ->
                _state.update { it.copy(icons = icons) }
            }
        }
    }

    fun onAction(action: ApplicationsAction) {
        when (action) {
            ApplicationsAction.AddAccountClicked -> sendEffect(ApplicationsEffect.NavigateToOnboarding)
            ApplicationsAction.OpenIntroduction -> sendEffect(ApplicationsEffect.NavigateToIntroduction)
            ApplicationsAction.OpenSettings -> sendEffect(ApplicationsEffect.NavigateToSettings)
            is ApplicationsAction.InstallClicked -> manageApp.install(action.build)
            is ApplicationsAction.InstallationAnswered -> manageApp.answerInstallation(action.answer)
            ApplicationsAction.ScreenOpened -> openScreen()
            ApplicationsAction.RetryClicked -> retryRefresh()
            ApplicationsAction.NoticeShown -> _state.update { currentState -> currentState.copy(notice = null) }
            ApplicationsAction.RefreshClicked -> refreshStoreApps()
            is ApplicationsAction.ApplicationClicked -> sendEffect(
                ApplicationsEffect.NavigateToDetails(action.storeAppPackageId),
            )
            is ApplicationsAction.QueryChanged -> _state.update { currentState ->
                currentState.copy(query = action.query)
            }
        }
    }

    private fun openScreen() {
        observeStoreApps()
        viewModelScope.launch { installedApps.refreshAll().recordFailure("readInstalledApps") }
    }

    private fun retryRefresh() {
        retryStoreAppObservation()
        refreshStoreApps()
    }

    private fun observeStoreApps() {
        if (storeAppObservationJob?.isActive == true) return
        storeAppObservationJob = viewModelScope.launch {
            observeApplications().collect { overview ->
                when (overview) {
                    is AppResult.Success -> showOverview(overview.value)
                    is AppResult.Failure -> showStoreAppObservationError(overview)
                }
            }
        }
    }

    private fun showOverview(overview: ApplicationsOverview) {
        _state.update {
            it.copy(isLoading = false, applications = overview.apps, accounts = overview.accounts, error = null)
        }
    }

    private fun retryStoreAppObservation() {
        storeAppObservationJob?.cancel()
        storeAppObservationJob = null

        _state.update { currentState ->
            currentState.copy(isLoading = currentState.applications.isEmpty(), error = null)
        }

        observeStoreApps()
    }

    private fun showStoreAppObservationError(observationFailure: AppResult.Failure) {
        observationFailure.recordFailure("observeApps")
        _state.update { currentState ->
            currentState.copy(
                isLoading = false,
                error = observationFailure.error,
                notice = observationFailure.error.toUserNotice().takeIf { currentState.applications.isNotEmpty() },
            )
        }
    }

    private fun refreshStoreApps() {
        if (storeAppRefreshJob?.isActive == true) return

        _state.update { it.copy(isRefreshing = true) }
        storeAppRefreshJob = viewModelScope.launch {
            when (val refresh = refreshApps()) {
                is AppResult.Success -> showRefreshSummary(refresh.value)
                is AppResult.Failure -> _state.update {
                    it.copy(isRefreshing = false, error = refresh.error, notice = refresh.error.toUserNotice())
                }
            }
        }
    }

    private fun showRefreshSummary(summary: StoreAppRefreshSummary) {
        val error = summary.firstAccountError
        val notice = error?.toUserNotice() ?: summary.notificationError?.toUserNotice(
            createUiText(R.string.applications_notification_failure),
        )
        _state.update { it.copy(isRefreshing = false, error = error, notice = notice) }
    }

    private fun sendEffect(effect: ApplicationsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }
}
