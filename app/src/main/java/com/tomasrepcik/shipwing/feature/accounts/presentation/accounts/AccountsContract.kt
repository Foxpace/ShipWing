package com.tomasrepcik.shipwing.feature.accounts.presentation.accounts

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.Account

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
