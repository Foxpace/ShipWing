package com.tomasrepcik.shipwing.feature.settings.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.uiText
import com.tomasrepcik.shipwing.core.common.userMessage
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SecureDataEraser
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
    private val settings: SettingsRepository,
    private val dataEraser: SecureDataEraser,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()
    private val _effects = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = _effects.receiveAsFlow()
    private var observationJob: Job? = null

    fun onAction(action: SettingsAction) {
        when (action) {
            SettingsAction.Started -> observe()
            is SettingsAction.PrivacyLockChanged -> save { settings.setPrivacyLock(action.enabled) }
            is SettingsAction.CellularMetadataChanged -> save {
                settings.setAllowCellularMetadata(action.enabled)
            }
            is SettingsAction.ThemeModeChanged -> save { settings.setThemeMode(action.themeMode) }
            is SettingsAction.TrackNotificationsChanged -> save {
                settings.setTrackNotifications(action.trackType, action.status)
            }
            SettingsAction.EraseAllClicked -> sendEffect(SettingsEffect.ConfirmEraseAll)
            SettingsAction.EraseAllConfirmed -> eraseAll()
            SettingsAction.EraseAllCancelled -> Unit
        }
    }

    private fun observe() {
        if (observationJob != null) return
        observationJob = viewModelScope.launch {
            settings.observeSettings().collect { result ->
                when (result) {
                    is AppResult.Success -> _state.update { state ->
                        state.copy(isLoading = false, settings = result.value, error = null)
                    }
                    is AppResult.Failure -> _state.update { state ->
                        state.copy(isLoading = false, error = result.error, userMessage = result.error.userMessage())
                    }
                }
            }
        }
    }

    private fun save(operation: suspend () -> AppResult<Unit>) {
        viewModelScope.launch {
            if (operation() is AppResult.Failure) {
                _effects.send(SettingsEffect.ShowMessage(uiText(R.string.settings_save_failed)))
            }
        }
    }

    private fun sendEffect(effect: SettingsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun eraseAll() {
        viewModelScope.launch {
            when (dataEraser.eraseAll()) {
                is AppResult.Success -> _effects.send(SettingsEffect.RestartAfterErase)
                is AppResult.Failure -> _effects.send(
                    SettingsEffect.ShowMessage(uiText(R.string.settings_erase_failed)),
                )
            }
        }
    }
}
