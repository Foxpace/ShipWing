package com.tomasrepcik.shipwing.feature.applications.presentation.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.createUiText
import com.tomasrepcik.shipwing.core.common.toUserMessage
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.TrackNotificationRules
import com.tomasrepcik.shipwing.core.model.StoreAppNotificationRuleMode
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.applications.domain.repository.StoreAppRepository
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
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

class ApplicationDetailsViewModel(
    private val storeAppRepository: StoreAppRepository,
    private val settingsRepository: SettingsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val storeAppPackageId = StoreAppPackageId(
        AccountId(checkNotNull(savedStateHandle[ACCOUNT_ID_ARG])),
        checkNotNull(savedStateHandle[PACKAGE_ARG]),
    )
    private val _state = MutableStateFlow(ApplicationDetailsUiState(packageName = storeAppPackageId.packageName))
    val state: StateFlow<ApplicationDetailsUiState> = _state.asStateFlow()
    private val _effects = Channel<ApplicationDetailsEffect>(Channel.BUFFERED)
    val effects: Flow<ApplicationDetailsEffect> = _effects.receiveAsFlow()
    private var detailsObservationJob: Job? = null

    fun onAction(action: ApplicationDetailsAction) {
        when (action) {
            ApplicationDetailsAction.ScreenOpened -> observeApplicationDetails()
            ApplicationDetailsAction.RetryClicked -> retryDetailsObservation()
            ApplicationDetailsAction.BackClicked -> sendEffect(ApplicationDetailsEffect.NavigateBack)
            is ApplicationDetailsAction.BuildClicked -> sendEffect(
                ApplicationDetailsEffect.NavigateToBuild(action.build),
            )
            is ApplicationDetailsAction.VersionLookupChanged -> _state.update { currentState ->
                currentState.copy(versionLookup = action.versionCodeInput, lookupMessage = null)
            }
            ApplicationDetailsAction.LookupClicked -> lookupStoreAppBuild()
            is ApplicationDetailsAction.NotificationOverrideChanged -> saveNotificationOverride(action.override)
            is ApplicationDetailsAction.TrackNotificationChanged -> saveTrackNotificationRule(
                action.trackType,
                action.status,
            )
        }
    }

    private fun observeApplicationDetails() {
        if (detailsObservationJob?.isActive == true) return
        detailsObservationJob = viewModelScope.launch {
            combine(
                storeAppRepository.observeStoreAppBuilds(storeAppPackageId),
                storeAppRepository.observeStoreAppPackages(),
                settingsRepository.observeStoreAppNotifications(storeAppPackageId),
            ) { storeAppBuildsResult, storeAppPackagesResult, notificationRulesResult ->
                Triple(storeAppBuildsResult, storeAppPackagesResult, notificationRulesResult)
            }.collect { (storeAppBuildsResult, storeAppPackagesResult, notificationRulesResult) ->
                    when {
                        storeAppBuildsResult is AppResult.Failure -> showDetailsError(storeAppBuildsResult)
                        storeAppPackagesResult is AppResult.Failure -> showDetailsError(storeAppPackagesResult)
                        notificationRulesResult is AppResult.Failure -> showDetailsError(notificationRulesResult)
                        storeAppBuildsResult is AppResult.Success && storeAppPackagesResult is AppResult.Success &&
                            notificationRulesResult is AppResult.Success ->
                            _state.update { currentState ->
                                currentState.copy(
                                    isLoading = false,
                                    releases = storeAppBuildsResult.value,
                                    installedVersionCode = storeAppPackagesResult.value
                                        .firstOrNull { storeAppPackage ->
                                            storeAppPackage.storeAppPackageId == storeAppPackageId
                                        }
                                        ?.installedVersionCode,
                                    applicationNotifications = notificationRulesResult.value,
                                    error = null,
                                )
                            }
                    }
                }
        }
    }

    private fun retryDetailsObservation() {
        detailsObservationJob?.cancel()
        detailsObservationJob = null

        _state.update { currentState ->
            currentState.copy(isLoading = currentState.releases.isEmpty(), error = null)
        }

        observeApplicationDetails()
    }

    private fun showDetailsError(detailsFailure: AppResult.Failure) {
        _state.update { currentState ->
            currentState.copy(isLoading = false, error = detailsFailure.error)
        }
    }

    private fun saveNotificationOverride(notificationOverride: StoreAppNotificationRuleMode) {
        val currentNotificationRules = _state.value.applicationNotifications.trackRules
        saveNotificationRules(
            if (notificationOverride == StoreAppNotificationRuleMode.CUSTOM) currentNotificationRules else null,
        )
    }

    private fun saveTrackNotificationRule(trackType: TrackType, status: NotificationStatus) {
        val currentNotificationRules = _state.value.applicationNotifications.trackRules
        saveNotificationRules(currentNotificationRules.copyWithStatus(trackType, status))
    }

    private fun saveNotificationRules(trackRules: TrackNotificationRules?) {
        viewModelScope.launch {
            val notificationSaveResult = settingsRepository.setStoreAppNotifications(
                storeAppPackageId,
                trackRules,
            )

            if (notificationSaveResult is AppResult.Failure) {
                _state.update { currentState ->
                    currentState.copy(error = notificationSaveResult.error)
                }
            }
        }
    }

    private fun lookupStoreAppBuild() {
        val versionCode = _state.value.versionLookup.toLongOrNull()
        if (versionCode == null) {
            _state.update { currentState ->
                currentState.copy(lookupMessage = createUiText(R.string.details_numeric_version_required))
            }
            return
        }

        viewModelScope.launch {
            when (val versionLookupResult = storeAppRepository.lookupStoreAppBuild(storeAppPackageId, versionCode)) {
                is AppResult.Success -> _state.update { currentState ->
                    currentState.copy(
                        lookupMessage = if (versionLookupResult.value == null) {
                            createUiText(R.string.details_version_unavailable, versionCode)
                        } else {
                            createUiText(R.string.details_version_available, versionCode)
                        },
                    )
                }
                is AppResult.Failure -> _state.update { currentState ->
                    currentState.copy(lookupMessage = versionLookupResult.error.toUserMessage())
                }
            }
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
