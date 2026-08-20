@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.accounts.presentation.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.designsystem.localized
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.core.model.AccountType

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
            state.accounts.isEmpty() -> EmptyState(
                title = stringResource(R.string.accounts_empty_title),
                message = state.userMessage?.localized() ?: stringResource(R.string.accounts_empty_message),
                modifier = Modifier.padding(padding),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(
                    start = ShipWingSpacing.screen,
                    top = ShipWingSpacing.compact,
                    end = ShipWingSpacing.screen,
                    bottom = ShipWingSpacing.section,
                ),
                verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
            ) {
                items(state.accounts, key = { account -> account.id.value }) { account ->
                    AccountCard(account, onAction)
                }
            }
        }
    }
    val pendingRemoval = state.accounts.firstOrNull { account -> account.id == state.pendingRemovalId }
    if (pendingRemoval != null) {
        AlertDialog(
            onDismissRequest = { onAction(AccountsAction.RemoveCancelled) },
            title = { Text(stringResource(R.string.account_remove_title, pendingRemoval.label)) },
            text = {
                Text(
                    removalMessage(pendingRemoval.type),
                )
            },
            confirmButton = {
                Button(
                    onClick = { onAction(AccountsAction.RemoveConfirmed) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.action_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { onAction(AccountsAction.RemoveCancelled) }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun AccountCard(account: AccountProfile, onAction: (AccountsAction) -> Unit) {
    var label by remember(account.label) { mutableStateOf(account.label) }
    ShipWingCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(ShipWingSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProviderIcon(account.type)
                Spacer(Modifier.width(ShipWingSpacing.item))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact / 2)) {
                    Text(account.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        account.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(
                            R.string.account_summary,
                            account.type.displayName(),
                            stringResource(
                                if (account.isConnected) R.string.account_connected else R.string.account_disconnected,
                            ),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AccountMenu(account, onAction)
            }
            OutlinedTextField(
                value = label,
                onValueChange = { value -> label = value },
                label = { Text(stringResource(R.string.account_display_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onAction(AccountsAction.RenameSubmitted(account.id, label.trim())) },
                enabled = label.isNotBlank() && label.trim() != account.label,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}

@Composable
private fun ProviderIcon(type: AccountType) {
    Surface(
        modifier = Modifier.size(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            when (type) {
                AccountType.GOOGLE -> Text(
                    "G",
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
                AccountType.SERVICE_ACCOUNT -> Icon(
                    Icons.Outlined.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun AccountMenu(account: AccountProfile, onAction: (AccountsAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.account_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.account_remove), color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    expanded = false
                    onAction(AccountsAction.RemoveClicked(account.id))
                },
            )
        }
    }
}

@Composable
private fun AccountType.displayName(): String = when (this) {
    AccountType.GOOGLE -> stringResource(R.string.account_type_google)
    AccountType.SERVICE_ACCOUNT -> stringResource(R.string.account_type_service)
}

@Composable
private fun removalMessage(type: AccountType): String = when (type) {
    AccountType.GOOGLE -> stringResource(R.string.account_remove_google_message)
    AccountType.SERVICE_ACCOUNT -> stringResource(R.string.account_remove_service_message)
}

@Preview(showBackground = true)
@Composable
private fun AccountsPreview() {
    ShipWingTheme {
        AccountsScreen(
            AccountsUiState(
                isLoading = false,
                accounts = listOf(
                    AccountProfile(AccountId("1"), "QA", AccountType.GOOGLE, "qa@example.com", true, null),
                ),
            ),
            onAction = {},
        )
    }
}
