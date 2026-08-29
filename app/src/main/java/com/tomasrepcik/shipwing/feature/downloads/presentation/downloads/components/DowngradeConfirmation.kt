package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R

@Composable
internal fun DowngradeConfirmation(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.downloads_downgrade_title)) },
        text = { Text(stringResource(R.string.downloads_downgrade_message)) },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(stringResource(R.string.downloads_uninstall_and_install))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
