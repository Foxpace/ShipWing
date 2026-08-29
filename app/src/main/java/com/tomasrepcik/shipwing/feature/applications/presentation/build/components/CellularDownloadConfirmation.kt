package com.tomasrepcik.shipwing.feature.applications.presentation.build.components

import android.text.format.Formatter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R

@Composable
internal fun CellularDownloadConfirmation(
    downloadSizeBytes: Long?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val knownDownloadSize = downloadSizeBytes?.let { bytes ->
        Formatter.formatFileSize(context, bytes)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.build_download_mobile_title)) },
        text = {
            Text(
                listOfNotNull(
                    knownDownloadSize?.let { formattedSize ->
                        stringResource(R.string.build_known_download_size, formattedSize)
                    },
                    stringResource(R.string.build_mobile_approval_message),
                ).joinToString(" "),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.action_download_once))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
