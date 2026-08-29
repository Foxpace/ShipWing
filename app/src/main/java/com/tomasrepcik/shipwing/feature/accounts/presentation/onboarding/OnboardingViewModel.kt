package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.core.common.AppResult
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
    private val accountRepository: AccountRepository,
    private val connectGoogleAccountUseCase: ConnectGoogleAccountUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()
    private val _effects = Channel<OnboardingEffect>(Channel.BUFFERED)
    val effects: Flow<OnboardingEffect> = _effects.receiveAsFlow()

    fun onAction(action: OnboardingAction) {
        when (action) {
            is OnboardingAction.ServiceAccountJsonChanged -> _state.update { currentState ->
                currentState.copy(serviceAccountJson = action.serviceAccountJson, error = null)
            }
            is OnboardingAction.ServiceAccountFileLoaded -> _state.update { currentState ->
                currentState.copy(serviceAccountJson = action.serviceAccountJson)
            }
            OnboardingAction.ServiceAccountFilePickerClicked ->
                sendEffect(OnboardingEffect.OpenServiceAccountFilePicker)
            OnboardingAction.ImportServiceAccountClicked -> importServiceAccount()
            OnboardingAction.ConnectGoogleAccountClicked -> startGoogleAuthorization()
            is OnboardingAction.GoogleAuthorizationSucceeded -> saveGoogleAccount(action)
            is OnboardingAction.GoogleAuthorizationFailed -> _state.update { currentState ->
                currentState.copy(isSaving = false, error = action.error)
            }
            OnboardingAction.BackClicked -> sendEffect(OnboardingEffect.NavigateBack)
        }
    }

    private fun importServiceAccount() {
        if (_state.value.isSaving) return

        viewModelScope.launch {
            _state.update { currentState -> currentState.copy(isSaving = true) }

            when (
                val accountImportResult = accountRepository.importServiceAccount(
                    _state.value.serviceAccountJson,
                )
            ) {
                is AppResult.Success -> _effects.send(OnboardingEffect.NavigateBack)
                is AppResult.Failure -> _state.update { currentState ->
                    currentState.copy(isSaving = false, error = accountImportResult.error)
                }
            }
        }
    }

    private fun startGoogleAuthorization() {
        if (_state.value.isSaving) return

        _state.update { currentState -> currentState.copy(isSaving = true, error = null) }

        sendEffect(OnboardingEffect.RequestGoogleAuthorization)
    }

    private fun saveGoogleAccount(action: OnboardingAction.GoogleAuthorizationSucceeded) {
        viewModelScope.launch {
            when (val accountConnectionResult = connectGoogleAccountUseCase(action.accessToken)) {
                is AppResult.Success -> _effects.send(OnboardingEffect.NavigateBack)
                is AppResult.Failure -> _state.update { currentState ->
                    currentState.copy(isSaving = false, error = accountConnectionResult.error)
                }
            }
        }
    }

    private fun sendEffect(effect: OnboardingEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }
}
