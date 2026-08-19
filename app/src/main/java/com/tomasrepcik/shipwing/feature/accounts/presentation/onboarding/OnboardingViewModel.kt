package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.userMessage
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.ConnectGoogleAccountUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val accounts: AccountRepository,
    private val connectGoogleAccount: ConnectGoogleAccountUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()
    private val _effects = Channel<OnboardingEffect>(Channel.BUFFERED)
    val effects: Flow<OnboardingEffect> = _effects.receiveAsFlow()

    fun onAction(action: OnboardingAction) {
        when (action) {
            is OnboardingAction.ServiceAccountJsonChanged -> _state.update { state ->
                state.copy(serviceAccountJson = action.value, error = null, userMessage = null)
            }
            is OnboardingAction.ServiceAccountFileLoaded -> _state.update { state ->
                state.copy(serviceAccountJson = action.value)
            }
            OnboardingAction.ServiceAccountFilePickerClicked ->
                sendEffect(OnboardingEffect.OpenServiceAccountFilePicker)
            OnboardingAction.ImportServiceAccountClicked -> importServiceAccount()
            OnboardingAction.ConnectGoogleAccountClicked -> startGoogleAuthorization()
            is OnboardingAction.GoogleAuthorizationSucceeded -> saveGoogleAccount(action)
            is OnboardingAction.GoogleAuthorizationFailed -> _state.update { state ->
                state.copy(isSaving = false, userMessage = action.message)
            }
            OnboardingAction.BackClicked -> sendEffect(OnboardingEffect.NavigateBack)
        }
    }

    private fun importServiceAccount() {
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update { state -> state.copy(isSaving = true) }
            when (val result = accounts.importServiceAccount(_state.value.serviceAccountJson)) {
                is AppResult.Success -> _effects.send(OnboardingEffect.NavigateBack)
                is AppResult.Failure -> _state.update { state ->
                    state.copy(isSaving = false, error = result.error, userMessage = result.error.userMessage())
                }
            }
        }
    }

    private fun startGoogleAuthorization() {
        if (_state.value.isSaving) return
        _state.update { state -> state.copy(isSaving = true, error = null, userMessage = null) }
        sendEffect(OnboardingEffect.RequestGoogleAuthorization)
    }

    private fun saveGoogleAccount(action: OnboardingAction.GoogleAuthorizationSucceeded) {
        viewModelScope.launch {
            when (val result = connectGoogleAccount(action.accessToken)) {
                is AppResult.Success -> _effects.send(OnboardingEffect.NavigateBack)
                is AppResult.Failure -> _state.update { state ->
                    state.copy(isSaving = false, error = result.error, userMessage = result.error.userMessage())
                }
            }
        }
    }

    private fun sendEffect(effect: OnboardingEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }
}
