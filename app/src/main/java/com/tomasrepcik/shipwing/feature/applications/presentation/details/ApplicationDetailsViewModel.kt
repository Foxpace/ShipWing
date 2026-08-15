package com.tomasrepcik.shipwing.feature.applications.presentation.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.userMessage
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.NotificationPreferences
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.applications.domain.repository.CatalogRepository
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
    private val catalog: CatalogRepository,
    private val settings: SettingsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val identity = AppIdentity(
        AccountId(checkNotNull(savedStateHandle[ACCOUNT_ID_ARG])),
        checkNotNull(savedStateHandle[PACKAGE_ARG]),
    )
    private val _state = MutableStateFlow(ApplicationDetailsUiState(packageName = identity.packageName))
    val state: StateFlow<ApplicationDetailsUiState> = _state.asStateFlow()
    private val _effects = Channel<ApplicationDetailsEffect>(Channel.BUFFERED)
    val effects: Flow<ApplicationDetailsEffect> = _effects.receiveAsFlow()
    private var observationJob: Job? = null

    fun onAction(action: ApplicationDetailsAction) {
        when (action) {
            ApplicationDetailsAction.Started -> observe()
            ApplicationDetailsAction.BackClicked -> sendEffect(ApplicationDetailsEffect.NavigateBack)
            is ApplicationDetailsAction.BuildClicked -> sendEffect(
                ApplicationDetailsEffect.NavigateToBuild(action.build),
            )
            is ApplicationDetailsAction.VersionLookupChanged -> _state.update { state ->
                state.copy(versionLookup = action.value, lookupMessage = null)
            }
            ApplicationDetailsAction.LookupClicked -> lookup()
            is ApplicationDetailsAction.NotificationOverrideChanged -> setOverride(action.enabled)
            is ApplicationDetailsAction.TrackNotificationChanged -> setTrackRule(action.trackType, action.enabled)
        }
    }

    private fun observe() {
        if (observationJob != null) return
        observationJob = viewModelScope.launch {
            combine(
                catalog.observeReleases(identity),
                catalog.observeApplications(),
                settings.observeApplicationNotifications(identity),
            ) { releases, applications, notifications -> Triple(releases, applications, notifications) }
                .collect { (releases, applications, notifications) ->
                    when {
                        releases is AppResult.Failure -> showError(releases)
                        applications is AppResult.Failure -> showError(applications)
                        notifications is AppResult.Failure -> showError(notifications)
                        releases is AppResult.Success && applications is AppResult.Success &&
                            notifications is AppResult.Success ->
                            _state.update { state ->
                                state.copy(
                                    isLoading = false,
                                    releases = releases.value,
                                    installedVersionCode = applications.value
                                        .firstOrNull { application -> application.identity == identity }
                                        ?.installedVersionCode,
                                    applicationNotifications = notifications.value,
                                    error = null,
                                )
                            }
                    }
                }
        }
    }

    private fun showError(result: AppResult.Failure) {
        _state.update { state ->
            state.copy(isLoading = false, error = result.error, userMessage = result.error.userMessage())
        }
    }

    private fun setOverride(enabled: Boolean) {
        val rules = _state.value.applicationNotifications.rules
        saveNotificationRules(if (enabled) rules else null)
    }

    private fun setTrackRule(trackType: TrackType, enabled: Boolean) {
        val current = _state.value.applicationNotifications.rules
        val updated = when (trackType) {
            TrackType.INTERNAL -> current.copy(internal = enabled)
            TrackType.CLOSED -> current.copy(closed = enabled)
            TrackType.OPEN -> current.copy(open = enabled)
            TrackType.PRODUCTION -> current.copy(production = enabled)
        }
        saveNotificationRules(updated)
    }

    private fun saveNotificationRules(preferences: NotificationPreferences?) {
        viewModelScope.launch {
            if (settings.setApplicationNotifications(identity, preferences) is AppResult.Failure) {
                _state.update { state -> state.copy(userMessage = "Notification override could not be saved.") }
            }
        }
    }

    private fun lookup() {
        val versionCode = _state.value.versionLookup.toLongOrNull()
        if (versionCode == null) {
            _state.update { state -> state.copy(lookupMessage = "Enter a numeric version code.") }
            return
        }
        viewModelScope.launch {
            when (val result = catalog.lookupVersion(identity, versionCode)) {
                is AppResult.Success -> _state.update { state ->
                    state.copy(
                        lookupMessage = if (result.value == null) {
                            "Version $versionCode is unavailable from Google Play and the local cache."
                        } else {
                            "Version $versionCode is available below."
                        },
                    )
                }
                is AppResult.Failure -> _state.update { state ->
                    state.copy(lookupMessage = result.error.userMessage())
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
