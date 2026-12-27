package com.tomasrepcik.shipwing.accounts.manage

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.tomasrepcik.shipwing.platform.design.EmptyState
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.platform.design.LoadingState
import com.tomasrepcik.shipwing.platform.design.ShipWingTheme
import com.tomasrepcik.shipwing.platform.design.ShipWingTopBar
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.accounts.AccountType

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
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = { onAction(AccountsAction.BackClicked) },
                actions = {
                    IconButton(onClick = { onAction(AccountsAction.AddClicked) }) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.action_add_account))
                    }
                },
            )
        },
    ) { padding ->
        AccountsContent(state, onAction, Modifier.padding(padding))
    }

    PendingAccountRemovalConfirmation(state, onAction)
}

@Composable
private fun AccountsContent(
    state: AccountsUiState,
    onAction: (AccountsAction) -> Unit,
    modifier: Modifier,
) {
    when {
        state.isLoading -> LoadingState(modifier)
        state.error != null -> ErrorScreen(
            error = state.error,
            title = stringResource(R.string.accounts_title),
            modifier = modifier,
            actionLabel = stringResource(R.string.action_retry),
            onActionClick = { onAction(AccountsAction.RetryClicked) },
        )
        state.accounts.isEmpty() -> EmptyState(
            title = stringResource(R.string.accounts_empty_title),
            message = stringResource(R.string.accounts_empty_message),
            modifier = modifier,
        )
        else -> AccountList(
            accounts = state.accounts,
            onRemove = { accountId -> onAction(AccountsAction.RemoveClicked(accountId)) },
            modifier = modifier,
        )
    }
}

@Composable
private fun PendingAccountRemovalConfirmation(
    state: AccountsUiState,
    onAction: (AccountsAction) -> Unit,
) {
    val pendingRemoval = state.pendingRemoval ?: return
    AccountRemovalConfirmation(
        account = pendingRemoval,
        onConfirm = { onAction(AccountsAction.RemoveConfirmed) },
        onDismiss = { onAction(AccountsAction.RemoveCancelled) },
    )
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
