package com.tomasrepcik.shipwing.feature.accounts.presentation.accounts

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile

data class AccountsUiState(
    val isLoading: Boolean = true,
    val accounts: List<AccountProfile> = emptyList(),
    val pendingRemovalId: AccountId? = null,
    val error: AppError? = null,
    val userMessage: String? = null,
)

sealed interface AccountsAction {
    data object Started : AccountsAction
    data object AddClicked : AccountsAction
    data class RemoveClicked(val id: AccountId) : AccountsAction
    data object RemoveConfirmed : AccountsAction
    data object RemoveCancelled : AccountsAction
    data class RenameSubmitted(val id: AccountId, val label: String) : AccountsAction
}

sealed interface AccountsEffect {
    data object NavigateToOnboarding : AccountsEffect
    data class ShowMessage(val message: String) : AccountsEffect
}
