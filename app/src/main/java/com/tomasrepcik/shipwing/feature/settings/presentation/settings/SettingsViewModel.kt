package com.tomasrepcik.shipwing.feature.settings.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.createUiText
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SecureDataEraser
import com.tomasrepcik.shipwing.feature.settings.domain.usecase.PrivacySession
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val secureDataEraser: SecureDataEraser,
    private val privacySession: PrivacySession,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()
    private val _effects = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = _effects.receiveAsFlow()
    private var settingsObservationJob: Job? = null
    private var pendingPrivacyLockChange: Boolean? = null

    @Suppress("CyclomaticComplexMethod")
    fun onAction(action: SettingsAction) {
        when (action) {
            SettingsAction.ScreenOpened -> observeSettings()
            SettingsAction.RetryClicked -> retryObservation()
            SettingsAction.NoticeShown -> _state.update { currentState -> currentState.copy(notice = null) }
            is SettingsAction.PrivacyLockChangeRequested -> requestPrivacyLockChange(action.enabled)
            is SettingsAction.PrivacyLockChangeAuthenticated ->
                saveAuthenticatedPrivacyLockChange(action.enabled)
            SettingsAction.PrivacyLockChangeAuthenticationFailed -> pendingPrivacyLockChange = null
            is SettingsAction.CellularMetadataChanged -> saveSettings {
                settingsRepository.setAllowCellularMetadata(action.enabled)
            }
            is SettingsAction.ThemeModeChanged -> saveSettings {
                settingsRepository.setThemeMode(action.themeMode)
            }
            is SettingsAction.TrackNotificationsChanged -> saveSettings {
                settingsRepository.setTrackNotifications(action.trackType, action.status)
            }
            SettingsAction.EraseAllClicked -> sendEffect(SettingsEffect.ConfirmEraseAll)
            SettingsAction.EraseAllConfirmed -> eraseAll()
            SettingsAction.EraseAllCancelled -> Unit
        }
    }

    private fun observeSettings() {
        if (settingsObservationJob?.isActive == true) return
        settingsObservationJob = viewModelScope.launch {
            settingsRepository.observeSettings().collect { settingsObservationResult ->
                when (settingsObservationResult) {
                    is AppResult.Success -> _state.update { currentState ->
                        currentState.copy(
                            isLoading = false,
                            settings = settingsObservationResult.value,
                            error = null,
                        )
                    }
                    is AppResult.Failure -> _state.update { currentState ->
                        currentState.copy(isLoading = false, error = settingsObservationResult.error)
                    }
                }
            }
        }
    }

    private fun retryObservation() {
        settingsObservationJob?.cancel()
        settingsObservationJob = null

        _state.update { currentState ->
            currentState.copy(isLoading = true, error = null)
        }

        observeSettings()
    }

    private fun requestPrivacyLockChange(enabled: Boolean) {
        if (pendingPrivacyLockChange != null) return

        pendingPrivacyLockChange = enabled
        sendEffect(SettingsEffect.AuthenticatePrivacyLockChange(enabled))
    }

    private fun saveAuthenticatedPrivacyLockChange(enabled: Boolean) {
        if (pendingPrivacyLockChange != enabled) return

        pendingPrivacyLockChange = null

        saveSettings { privacySession.changePrivacyLockAfterAuthentication(enabled) }
    }

    private fun saveSettings(settingsWrite: suspend () -> AppResult<Unit>) {
        viewModelScope.launch {
            if (settingsWrite() is AppResult.Failure) {
                _state.update { currentState ->
                    currentState.copy(notice = createUiText(R.string.settings_save_failed))
                }
            }
        }
    }

    private fun sendEffect(effect: SettingsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun eraseAll() {
        viewModelScope.launch {
            when (secureDataEraser.eraseAll()) {
                is AppResult.Success -> _effects.send(SettingsEffect.RestartAfterErase)
                is AppResult.Failure ->
                    _state.update { currentState ->
                        currentState.copy(notice = createUiText(R.string.settings_erase_failed))
                    }
            }
        }
    }
}
