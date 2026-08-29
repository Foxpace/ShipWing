package com.tomasrepcik.shipwing.feature.applications.presentation.applications.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsAction
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsUiState

@Composable
internal fun ManualPackageDialog(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
) {
    var accountsExpanded by remember { mutableStateOf(false) }
    val selectedAccountLabel = state.availableAccounts
        .firstOrNull { (accountId) -> accountId == state.manualAccountId }
        ?.second
        ?: stringResource(R.string.applications_choose_account)

    AlertDialog(
        onDismissRequest = { onAction(ApplicationsAction.ManualPackageCancelled) },
        title = { Text(stringResource(R.string.applications_add_package_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact)) {
                Text(stringResource(R.string.applications_add_package_message))
                TextButton(onClick = { accountsExpanded = true }) {
                    Text(selectedAccountLabel)
                }
                DropdownMenu(
                    expanded = accountsExpanded,
                    onDismissRequest = { accountsExpanded = false },
                ) {
                    state.availableAccounts.forEach { (accountId, accountLabel) ->
                        DropdownMenuItem(
                            text = { Text(accountLabel) },
                            onClick = {
                                accountsExpanded = false
                                onAction(ApplicationsAction.ManualAccountChanged(accountId))
                            },
                        )
                    }
                }
                OutlinedTextField(
                    value = state.manualPackageName,
                    onValueChange = { packageName ->
                        onAction(ApplicationsAction.ManualPackageChanged(packageName))
                    },
                    label = { Text(stringResource(R.string.applications_package_name)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAction(ApplicationsAction.ManualPackageConfirmed) },
                enabled = state.manualAccountId != null && state.manualPackageName.isNotBlank(),
            ) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = { onAction(ApplicationsAction.ManualPackageCancelled) }) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
