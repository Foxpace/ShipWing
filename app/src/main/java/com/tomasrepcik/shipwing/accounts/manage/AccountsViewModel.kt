package com.tomasrepcik.shipwing.accounts.manage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.accounts.AccountRepository
import com.tomasrepcik.shipwing.accounts.RemoveAccountUseCase
import com.tomasrepcik.shipwing.platform.AppResult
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
            AccountsAction.BackClicked -> sendEffect(AccountsEffect.NavigateBack)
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
            accountRepository.observeAccounts().collect { observation ->
                observation.recordFailure("observeAccounts")
                _state.update { current ->
                    when (observation) {
                        is AppResult.Success -> current.copy(
                            isLoading = false,
                            accounts = observation.value,
                            error = null,
                        )
                        is AppResult.Failure -> current.copy(isLoading = false, error = observation.error)
                    }
                }
            }
        }
    }

    private fun retryObservation() {
        accountObservationJob?.cancel()
        _state.update { currentState ->
            currentState.copy(isLoading = true, error = null)
        }

        observeAccounts()
    }

    private fun sendEffect(effect: AccountsEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    private fun confirmRemoval() {
        val accountId = _state.value.pendingRemovalId ?: return

        _state.update { currentState -> currentState.copy(pendingRemovalId = null) }

        viewModelScope.launch {
            val removal = removeAccountUseCase(accountId).recordFailure("removeAccount")
            if (removal is AppResult.Failure) {
                val notice = removal.error.toUserNotice(createUiText(R.string.account_update_failed))
                _state.update { it.copy(notice = notice) }
            }
        }
    }
}
