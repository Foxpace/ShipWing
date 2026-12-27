package com.tomasrepcik.shipwing.accounts.manage

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.accounts.AccountType

@Composable
internal fun AccountRemovalConfirmation(
    account: Account,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.account_remove_title, account.label)) },
        text = { Text(account.type.removalMessage()) },
        confirmButton = {
            Button(
                shape = MaterialTheme.shapes.small,
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) {
                Text(stringResource(R.string.action_remove))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun AccountType.removalMessage(): String = when (this) {
    AccountType.GOOGLE -> stringResource(R.string.account_remove_google_message)
    AccountType.SERVICE_ACCOUNT -> stringResource(R.string.account_remove_service_message)
}
