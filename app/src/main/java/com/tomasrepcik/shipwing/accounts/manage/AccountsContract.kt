package com.tomasrepcik.shipwing.accounts.manage

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.UiText
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.Account

data class AccountsUiState(
    val isLoading: Boolean = true,
    val accounts: List<Account> = emptyList(),
    val pendingRemovalId: AccountId? = null,
    val error: AppError? = null,
    val notice: UiText? = null,
)

sealed interface AccountsAction {
    data object ScreenOpened : AccountsAction
    data object RetryClicked : AccountsAction
    data object NoticeShown : AccountsAction
    data object AddClicked : AccountsAction
    data class RemoveClicked(val accountId: AccountId) : AccountsAction
    data object RemoveConfirmed : AccountsAction
    data object RemoveCancelled : AccountsAction
}

sealed interface AccountsEffect {
    data object NavigateToOnboarding : AccountsEffect
}
