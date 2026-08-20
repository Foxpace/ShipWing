package com.tomasrepcik.shipwing.feature.applications.presentation.applications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.uiText
import com.tomasrepcik.shipwing.core.common.userMessage
import com.tomasrepcik.shipwing.feature.applications.domain.repository.CatalogRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.applications.domain.usecase.SyncCatalogUseCase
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
    private val catalog: CatalogRepository,
    private val accounts: AccountRepository,
    private val syncCatalog: SyncCatalogUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(ApplicationsUiState())
    val state: StateFlow<ApplicationsUiState> = _state.asStateFlow()

    private val _effects = Channel<ApplicationsEffect>(Channel.BUFFERED)
    val effects: Flow<ApplicationsEffect> = _effects.receiveAsFlow()
    private var observationJob: Job? = null
    private var refreshJob: Job? = null

    fun onAction(action: ApplicationsAction) {
        when (action) {
            is ApplicationsDisplayAction -> handleDisplayAction(action)
            is ApplicationsCommandAction -> handleCommandAction(action)
        }
    }

    private fun handleCommandAction(action: ApplicationsCommandAction) {
        when (action) {
            ApplicationsAction.Started -> observe()
            ApplicationsAction.RefreshClicked -> refresh()
            ApplicationsAction.AddAccountClicked -> sendEffect(ApplicationsEffect.NavigateToOnboarding)
            ApplicationsAction.AddManualPackageClicked -> _state.update { state ->
                state.copy(
                    showManualPackageDialog = true,
                    manualAccountId = state.manualAccountId ?: state.availableAccounts.firstOrNull()?.first,
                )
            }
            is ApplicationsAction.ManualPackageChanged -> _state.update { state ->
                state.copy(manualPackageName = action.value)
            }
            is ApplicationsAction.ManualAccountChanged -> _state.update { state ->
                state.copy(manualAccountId = action.value)
            }
            ApplicationsAction.ManualPackageConfirmed -> addManualPackage()
            ApplicationsAction.ManualPackageCancelled -> _state.update { state ->
                state.copy(showManualPackageDialog = false, manualPackageName = "")
            }
            is ApplicationsAction.FavoriteClicked -> toggleFavorite(action)
            is ApplicationsAction.ApplicationClicked -> sendEffect(
                ApplicationsEffect.NavigateToDetails(action.identity),
            )
        }
    }

    private fun handleDisplayAction(action: ApplicationsDisplayAction) {
        val update: (ApplicationsUiState) -> ApplicationsUiState = when (action) {
            is ApplicationsAction.QueryChanged -> { state -> state.copy(query = action.value) }
            is ApplicationsAction.FavoritesOnlyChanged -> { state -> state.copy(favoritesOnly = action.value) }
            is ApplicationsAction.AccountFilterChanged -> { state -> state.copy(accountFilter = action.value) }
            is ApplicationsAction.InstalledFilterChanged -> { state -> state.copy(installedFilter = action.value) }
            is ApplicationsAction.NewBuildsOnlyChanged -> { state -> state.copy(newBuildsOnly = action.value) }
            is ApplicationsAction.SortChanged -> { state -> state.copy(sort = action.value) }
            is ApplicationsAction.GroupChanged -> { state -> state.copy(group = action.value) }
        }
        _state.update(update)
    }

    private fun observe() {
        if (observationJob != null) return
        observationJob = viewModelScope.launch {
            combine(catalog.observeApplications(), accounts.observeAccounts()) { apps, profiles -> apps to profiles }
                .collect { (apps, profiles) ->
                    when {
                        apps is AppResult.Failure -> showObservationError(apps)
                        profiles is AppResult.Failure -> showObservationError(profiles)
                        apps is AppResult.Success && profiles is AppResult.Success -> _state.update { state ->
                            state.copy(
                                isLoading = false,
                                applications = apps.value,
                                accounts = profiles.value,
                                error = null,
                            )
                        }
                    }
                }
        }
    }

    private fun showObservationError(result: AppResult.Failure) {
        _state.update { state ->
            state.copy(isLoading = false, error = result.error, userMessage = result.error.userMessage())
        }
    }

    private fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _state.update { state -> state.copy(isRefreshing = true) }
            when (val result = syncCatalog()) {
                is AppResult.Success -> {
                    val failures = result.value.failedAccountLabels
                    if (failures.isNotEmpty()) {
                        _effects.send(
                            ApplicationsEffect.ShowMessage(uiText(R.string.applications_refresh_partial_failure)),
                        )
                    }
                    _state.update { state -> state.copy(isRefreshing = false) }
                }
                is AppResult.Failure -> _state.update { state ->
                    state.copy(
                        isRefreshing = false,
                        error = result.error,
                        userMessage = result.error.userMessage(),
                    )
                }
            }
        }
    }

    private fun toggleFavorite(action: ApplicationsAction.FavoriteClicked) {
        viewModelScope.launch {
            if (catalog.toggleFavorite(action.identity) is AppResult.Failure) {
                _effects.send(ApplicationsEffect.ShowMessage(uiText(R.string.applications_favorite_update_failed)))
            }
        }
    }

    private fun addManualPackage() {
        val accountId = _state.value.manualAccountId ?: return
        val packageName = _state.value.manualPackageName
        viewModelScope.launch {
            when (catalog.addManualPackage(accountId, packageName)) {
                is AppResult.Success -> _state.update { state ->
                    state.copy(showManualPackageDialog = false, manualPackageName = "")
                }
                is AppResult.Failure -> _effects.send(
                    ApplicationsEffect.ShowMessage(uiText(R.string.applications_invalid_package)),
                )
            }
        }
    }

    private fun sendEffect(effect: ApplicationsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }
}
