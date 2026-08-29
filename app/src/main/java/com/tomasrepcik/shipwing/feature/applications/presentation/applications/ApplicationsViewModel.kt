package com.tomasrepcik.shipwing.feature.applications.presentation.applications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.common.createUiText
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.feature.applications.domain.repository.StoreAppRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.applications.domain.usecase.RefreshStoreAppsUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ApplicationsViewModel(
    private val storeAppRepository: StoreAppRepository,
    private val accountRepository: AccountRepository,
    private val refreshStoreAppsUseCase: RefreshStoreAppsUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(ApplicationsUiState())
    val state: StateFlow<ApplicationsUiState> = _state.asStateFlow()

    private val _effects = Channel<ApplicationsEffect>(Channel.BUFFERED)
    val effects: Flow<ApplicationsEffect> = _effects.receiveAsFlow()
    private var storeAppObservationJob: Job? = null
    private var storeAppRefreshJob: Job? = null

    @Suppress("CyclomaticComplexMethod")
    fun onAction(action: ApplicationsAction) {
        when (action) {
            ApplicationsAction.ScreenOpened -> observeStoreApps()
            ApplicationsAction.RetryClicked -> retryStoreAppObservation()
            ApplicationsAction.NoticeShown -> _state.update { currentState -> currentState.copy(notice = null) }
            ApplicationsAction.RefreshClicked -> refreshStoreApps()
            ApplicationsAction.AddManualPackageClicked -> _state.update { currentState ->
                currentState.copy(
                    showManualPackageDialog = true,
                    manualAccountId = currentState.manualAccountId
                        ?: currentState.availableAccounts.firstOrNull()?.first,
                )
            }
            is ApplicationsAction.ManualPackageChanged -> _state.update { currentState ->
                currentState.copy(manualPackageName = action.packageName)
            }
            is ApplicationsAction.ManualAccountChanged -> _state.update { currentState ->
                currentState.copy(manualAccountId = action.accountId)
            }
            ApplicationsAction.ManualPackageConfirmed -> addManualStorePackage()
            ApplicationsAction.ManualPackageCancelled -> _state.update { currentState ->
                currentState.copy(showManualPackageDialog = false, manualPackageName = "")
            }
            is ApplicationsAction.FavoriteClicked -> toggleApplicationFavorite(action.storeAppPackageId)
            is ApplicationsAction.ApplicationClicked -> sendEffect(
                ApplicationsEffect.NavigateToDetails(action.storeAppPackageId),
            )
            is ApplicationsAction.QueryChanged -> _state.update { currentState ->
                currentState.copy(query = action.query)
            }
            is ApplicationsAction.FavoritesOnlyChanged ->
                _state.update { currentState -> currentState.copy(favoritesOnly = action.isEnabled) }
            is ApplicationsAction.AccountFilterChanged ->
                _state.update { currentState -> currentState.copy(accountFilter = action.accountId) }
            is ApplicationsAction.InstalledFilterChanged ->
                _state.update { currentState -> currentState.copy(installedFilter = action.installedFilter) }
            is ApplicationsAction.NewBuildsOnlyChanged ->
                _state.update { currentState -> currentState.copy(newBuildsOnly = action.isEnabled) }
            is ApplicationsAction.SortChanged -> _state.update { currentState ->
                currentState.copy(sort = action.applicationSort)
            }
            is ApplicationsAction.GroupChanged -> _state.update { currentState ->
                currentState.copy(group = action.applicationGroup)
            }
        }
    }

    private fun observeStoreApps() {
        if (storeAppObservationJob?.isActive == true) return
        storeAppObservationJob = viewModelScope.launch {
            combine(
                storeAppRepository.observeStoreAppPackages(),
                accountRepository.observeAccounts(),
            ) { storeAppPackagesResult, accountsResult ->
                storeAppPackagesResult to accountsResult
            }.collect { (storeAppPackagesResult, accountsResult) ->
                    when {
                        storeAppPackagesResult is AppResult.Failure ->
                            showStoreAppObservationError(storeAppPackagesResult)
                        accountsResult is AppResult.Failure ->
                            showStoreAppObservationError(accountsResult)
                        storeAppPackagesResult is AppResult.Success &&
                            accountsResult is AppResult.Success ->
                            _state.update { currentState ->
                                currentState.copy(
                                    isLoading = false,
                                    applications = storeAppPackagesResult.value,
                                    accounts = accountsResult.value,
                                    error = null,
                                )
                            }
                    }
                }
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
        _state.update { currentState ->
            currentState.copy(isLoading = false, error = observationFailure.error)
        }
    }

    private fun refreshStoreApps() {
        if (storeAppRefreshJob?.isActive == true) return

        storeAppRefreshJob = viewModelScope.launch {
            _state.update { currentState -> currentState.copy(isRefreshing = true) }

            when (val storeAppRefreshResult = refreshStoreAppsUseCase()) {
                is AppResult.Success -> {
                    val failedAccountLabels = storeAppRefreshResult.value.failedAccountLabels

                    if (failedAccountLabels.isNotEmpty()) {
                        showNotice(createUiText(R.string.applications_refresh_partial_failure))
                    }

                    _state.update { currentState ->
                        currentState.copy(isRefreshing = false, error = null)
                    }
                }
                is AppResult.Failure -> _state.update { currentState ->
                    currentState.copy(
                        isRefreshing = false,
                        error = storeAppRefreshResult.error,
                    )
                }
            }
        }
    }

    private fun toggleApplicationFavorite(storeAppPackageId: StoreAppPackageId) {
        viewModelScope.launch {
            if (storeAppRepository.toggleFavorite(storeAppPackageId) is AppResult.Failure) {
                showNotice(createUiText(R.string.applications_favorite_update_failed))
            }
        }
    }

    private fun addManualStorePackage() {
        val accountId = _state.value.manualAccountId ?: return
        val packageName = _state.value.manualPackageName

        viewModelScope.launch {
            when (storeAppRepository.addStoreAppPackage(accountId, packageName)) {
                is AppResult.Success -> _state.update { currentState ->
                    currentState.copy(showManualPackageDialog = false, manualPackageName = "")
                }
                is AppResult.Failure -> showNotice(createUiText(R.string.applications_invalid_package))
            }
        }
    }

    private fun sendEffect(effect: ApplicationsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun showNotice(message: UiText) {
        _state.update { currentState -> currentState.copy(notice = message) }
    }
}
