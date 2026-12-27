package com.tomasrepcik.shipwing.accounts.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.AccountType
import com.tomasrepcik.shipwing.accounts.ConnectAccountUseCase
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.recordFailure
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val connectAccount: ConnectAccountUseCase,
    private val serviceAccountFiles: ServiceAccountFileReader,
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
            is OnboardingAction.ServiceAccountFileSelected -> readServiceAccountFile(action.fileReference)
            OnboardingAction.ServiceAccountFilePickerClicked ->
                sendEffect(OnboardingEffect.OpenServiceAccountFilePicker)
            OnboardingAction.ImportServiceAccountClicked -> importServiceAccount()
            OnboardingAction.ConnectGoogleAccountClicked -> startGoogleAuthorization()
            is OnboardingAction.GoogleAuthorizationSucceeded -> saveGoogleAccount(action)
            is OnboardingAction.GoogleAuthorizationFailed -> {
                action.error.recordFailure("googleAuthorization")
                _state.update { it.copy(isSaving = false, error = action.error) }
            }
            OnboardingAction.BackClicked -> sendEffect(OnboardingEffect.NavigateBack)
        }
    }

    private fun readServiceAccountFile(fileReference: String) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isReadingFile = true, error = null, accountType = AccountType.SERVICE_ACCOUNT) }
        viewModelScope.launch {
            when (val result = serviceAccountFiles.read(fileReference).recordFailure("readServiceAccount")) {
                is AppResult.Success -> _state.update {
                    it.copy(serviceAccountJson = result.value, isReadingFile = false)
                }
                is AppResult.Failure -> _state.update { it.copy(isReadingFile = false, error = result.error) }
            }
        }
    }

    private fun importServiceAccount() {
        if (_state.value.isBusy) return

        val json = _state.value.serviceAccountJson
        saveAccount(AccountType.SERVICE_ACCOUNT) { connectAccount.importServiceAccount(json) }
    }

    private fun startGoogleAuthorization() {
        if (_state.value.isBusy) return

        _state.update { it.copy(isSaving = true, error = null, accountType = AccountType.GOOGLE) }

        sendEffect(OnboardingEffect.RequestGoogleAuthorization)
    }

    private fun saveGoogleAccount(action: OnboardingAction.GoogleAuthorizationSucceeded) {
        saveAccount(AccountType.GOOGLE) { connectAccount.connectGoogle(action.accessToken) }
    }

    private fun saveAccount(type: AccountType, connect: suspend () -> AppResult<AccountId>) {
        _state.update { it.copy(isSaving = true, error = null, accountType = type) }
        viewModelScope.launch {
            when (val connection = connect()) {
                is AppResult.Success -> {
                    _state.update { it.copy(isSaving = false) }
                    _effects.send(OnboardingEffect.AccountConnected)
                }
                is AppResult.Failure -> _state.update { it.copy(isSaving = false, error = connection.error) }
            }
        }
    }

    private fun sendEffect(effect: OnboardingEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }
}
