package com.tomasrepcik.shipwing.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.UserNotice
import com.tomasrepcik.shipwing.platform.createUiText
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.toUserNotice
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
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
    private val privacyPolicyUrl: String,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()
    private val _effects = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = _effects.receiveAsFlow()
    private var settingsObservationJob: Job? = null
    private var pendingPrivacyLockChange: Boolean? = null

    fun onAction(action: SettingsAction) {
        when (action) {
            SettingsAction.BackClicked -> sendEffect(SettingsEffect.NavigateBack)
            is SettingsAction.Open -> sendEffect(action.destination(privacyPolicyUrl))
            SettingsAction.PrivacyPolicyUnavailable -> _state.update {
                it.copy(notice = UserNotice(createUiText(R.string.settings_privacy_policy_unavailable)))
            }
            SettingsAction.ScreenOpened -> observeSettings()
            SettingsAction.RetryClicked -> retryObservation()
            SettingsAction.NoticeShown -> _state.update { currentState -> currentState.copy(notice = null) }
            is SettingsAction.Change -> changeSetting(action)
            SettingsAction.EraseAllClicked -> requestEraseConfirmation()
            SettingsAction.EraseAllConfirmed -> eraseAll()
            SettingsAction.EraseAllCancelled -> cancelErase()
        }
    }

    private fun changeSetting(action: SettingsAction.Change) {
        when (action) {
            is SettingsAction.PrivacyLockChangeRequested -> requestPrivacyLockChange(action.enabled)
            is SettingsAction.PrivacyLockChangeAuthenticated ->
                saveAuthenticatedPrivacyLockChange(action.enabled)
            is SettingsAction.PrivacyLockChangeAuthenticationFailed -> {
                pendingPrivacyLockChange = null
                action.error.recordFailure("privacyLockSettingAuthentication")
            }
            is SettingsAction.CellularMetadataChanged -> saveSettings {
                settingsRepository.setAllowCellularMetadata(action.enabled)
            }
            is SettingsAction.ThemeModeChanged -> saveSettings {
                settingsRepository.setThemeMode(action.themeMode)
            }
        }
    }

    private fun observeSettings() {
        if (settingsObservationJob?.isActive == true) return
        settingsObservationJob = viewModelScope.launch {
            settingsRepository.observeSettings().collect { observation ->
                observation.recordFailure("observeSettings")
                _state.update { current ->
                    when (observation) {
                        is AppResult.Success -> current.copy(
                            isLoading = false,
                            settings = observation.value,
                            error = null,
                        )
                        is AppResult.Failure -> current.copy(isLoading = false, error = observation.error)
                    }
                }
            }
        }
    }

    private fun retryObservation() {
        settingsObservationJob?.cancel()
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
            val updateResult = settingsWrite().recordFailure("saveSettings")
            if (updateResult is AppResult.Failure) {
                _state.update { currentState ->
                    currentState.copy(
                        notice = updateResult.error.toUserNotice(createUiText(R.string.settings_save_failed)),
                    )
                }
            }
        }
    }

    private fun sendEffect(effect: SettingsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun requestEraseConfirmation() {
        if (state.value.eraseState != EraseState.IDLE) return
        _state.update { it.copy(eraseState = EraseState.AWAITING_CONFIRMATION) }
    }

    private fun cancelErase() {
        if (state.value.eraseState != EraseState.AWAITING_CONFIRMATION) return
        _state.update { it.copy(eraseState = EraseState.IDLE) }
    }

    private fun eraseAll() {
        if (state.value.eraseState != EraseState.AWAITING_CONFIRMATION) return
        _state.update { it.copy(eraseState = EraseState.ERASING) }
        viewModelScope.launch {
            when (val erase = secureDataEraser.eraseAll().recordFailure("eraseAll")) {
                is AppResult.Success -> _effects.send(SettingsEffect.RestartAfterErase)
                is AppResult.Failure -> {
                    val notice = erase.error.toUserNotice(createUiText(R.string.settings_erase_failed))
                    _state.update { it.copy(eraseState = EraseState.IDLE, notice = notice) }
                }
            }
        }
    }
}
