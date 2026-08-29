package com.tomasrepcik.shipwing.feature.accounts.presentation.accounts

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.ErrorScreen
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.Account
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.feature.accounts.presentation.accounts.components.AccountList
import com.tomasrepcik.shipwing.feature.accounts.presentation.accounts.components.AccountRemovalConfirmation

@Composable
fun AccountsScreen(
    state: AccountsUiState,
    onAction: (AccountsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShipWingTopBar(
                title = stringResource(R.string.accounts_title),
                actions = {
                    IconButton(onClick = { onAction(AccountsAction.AddClicked) }) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_add_account))
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.error != null -> ErrorScreen(
                error = state.error,
                title = stringResource(R.string.accounts_title),
                modifier = Modifier.padding(padding),
                actionLabel = stringResource(R.string.action_retry),
                onActionClick = { onAction(AccountsAction.RetryClicked) },
            )
            state.accounts.isEmpty() -> EmptyState(
                title = stringResource(R.string.accounts_empty_title),
                message = stringResource(R.string.accounts_empty_message),
                modifier = Modifier.padding(padding),
            )
            else -> AccountList(
                accounts = state.accounts,
                onRemove = { accountId -> onAction(AccountsAction.RemoveClicked(accountId)) },
                modifier = Modifier.padding(padding),
            )
        }
    }
    val pendingRemoval = state.accounts.firstOrNull { account -> account.id == state.pendingRemovalId }
    if (pendingRemoval != null) {
        AccountRemovalConfirmation(
            account = pendingRemoval,
            onConfirm = { onAction(AccountsAction.RemoveConfirmed) },
            onDismiss = { onAction(AccountsAction.RemoveCancelled) },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AccountsPreview() {
    ShipWingTheme {
        AccountsScreen(
            AccountsUiState(
                isLoading = false,
                accounts = listOf(
                    Account(AccountId("1"), "QA", AccountType.GOOGLE, "qa@example.com", true, null),
                ),
            ),
            onAction = {},
        )
    }
}
