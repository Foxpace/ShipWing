package com.tomasrepcik.shipwing.feature.accounts.presentation.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.uiText
import com.tomasrepcik.shipwing.core.common.userMessage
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
    private val accounts: AccountRepository,
    private val removeAccount: RemoveAccountUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(AccountsUiState())
    val state: StateFlow<AccountsUiState> = _state.asStateFlow()
    private val _effects = Channel<AccountsEffect>(Channel.BUFFERED)
    val effects: Flow<AccountsEffect> = _effects.receiveAsFlow()
    private var observationJob: Job? = null

    fun onAction(action: AccountsAction) {
        when (action) {
            AccountsAction.Started -> observe()
            AccountsAction.AddClicked -> sendEffect(AccountsEffect.NavigateToOnboarding)
            is AccountsAction.RemoveClicked -> _state.update { state ->
                state.copy(pendingRemovalId = action.id)
            }
            AccountsAction.RemoveConfirmed -> confirmRemoval()
            AccountsAction.RemoveCancelled -> _state.update { state -> state.copy(pendingRemovalId = null) }
            is AccountsAction.RenameSubmitted -> perform { accounts.updateLabel(action.id, action.label) }
        }
    }

    private fun observe() {
        if (observationJob != null) return
        observationJob = viewModelScope.launch {
            accounts.observeAccounts().collect { result ->
                when (result) {
                    is AppResult.Success -> _state.update { state ->
                        state.copy(isLoading = false, accounts = result.value, error = null)
                    }
                    is AppResult.Failure -> _state.update { state ->
                        state.copy(isLoading = false, error = result.error, userMessage = result.error.userMessage())
                    }
                }
            }
        }
    }

    private fun perform(operation: suspend () -> AppResult<Unit>) {
        viewModelScope.launch {
            if (operation() is AppResult.Failure) {
                _effects.send(AccountsEffect.ShowMessage(uiText(R.string.account_update_failed)))
            }
        }
    }

    private fun sendEffect(effect: AccountsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun confirmRemoval() {
        val accountId = _state.value.pendingRemovalId ?: return
        _state.update { state -> state.copy(pendingRemovalId = null) }
        perform { removeAccount(accountId) }
    }
}
