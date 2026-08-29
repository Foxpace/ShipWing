package com.tomasrepcik.shipwing.feature.accounts.presentation.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.createUiText
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.usecase.RemoveAccountUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AccountsViewModel(
    private val accountRepository: AccountRepository,
    private val removeAccountUseCase: RemoveAccountUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(AccountsUiState())
    val state: StateFlow<AccountsUiState> = _state.asStateFlow()
    private val _effects = Channel<AccountsEffect>(Channel.BUFFERED)
    val effects: Flow<AccountsEffect> = _effects.receiveAsFlow()
    private var accountObservationJob: Job? = null

    fun onAction(action: AccountsAction) {
        when (action) {
            AccountsAction.ScreenOpened -> observeAccounts()
            AccountsAction.RetryClicked -> retryObservation()
            AccountsAction.NoticeShown -> _state.update { currentState -> currentState.copy(notice = null) }
            AccountsAction.AddClicked -> sendEffect(AccountsEffect.NavigateToOnboarding)
            is AccountsAction.RemoveClicked -> _state.update { currentState ->
                currentState.copy(pendingRemovalId = action.accountId)
            }
            AccountsAction.RemoveConfirmed -> confirmRemoval()
            AccountsAction.RemoveCancelled -> _state.update { currentState ->
                currentState.copy(pendingRemovalId = null)
            }
        }
    }

    private fun observeAccounts() {
        if (accountObservationJob?.isActive == true) return
        accountObservationJob = viewModelScope.launch {
            accountRepository.observeAccounts().collect { accountObservationResult ->
                when (accountObservationResult) {
                    is AppResult.Success -> _state.update { currentState ->
                        currentState.copy(
                            isLoading = false,
                            accounts = accountObservationResult.value,
                            error = null,
                        )
                    }
                    is AppResult.Failure -> _state.update { currentState ->
                        currentState.copy(isLoading = false, error = accountObservationResult.error)
                    }
                }
            }
        }
    }

    private fun retryObservation() {
        accountObservationJob?.cancel()
        accountObservationJob = null

        _state.update { currentState ->
            currentState.copy(isLoading = true, error = null)
        }

        observeAccounts()
    }

    private fun runAccountUpdate(accountUpdate: suspend () -> AppResult<Unit>) {
        viewModelScope.launch {
            if (accountUpdate() is AppResult.Failure) {
                _state.update { currentState ->
                    currentState.copy(notice = createUiText(R.string.account_update_failed))
                }
            }
        }
    }

    private fun sendEffect(effect: AccountsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun confirmRemoval() {
        val accountId = _state.value.pendingRemovalId ?: return

        _state.update { currentState -> currentState.copy(pendingRemovalId = null) }

        runAccountUpdate { removeAccountUseCase(accountId) }
    }
}
