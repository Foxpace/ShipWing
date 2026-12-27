package com.tomasrepcik.shipwing.storeapps.manage

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.design.ErrorDetailsDialog
import com.tomasrepcik.shipwing.platform.design.resolveLocalizedText
import com.tomasrepcik.shipwing.platform.toDiagnosticIssue
import com.tomasrepcik.shipwing.platform.toUserMessage

@Composable
fun InstallationStatus(state: AppInstallationState) {
    val label = when (state) {
        is AppInstallationState.Preparing -> R.string.app_preparing
        is AppInstallationState.Downloading -> R.string.download_state_downloading
        is AppInstallationState.Installing, is InstallationPrompt.Permission -> return
        is AppInstallationState.Installed -> R.string.app_installed
        AppInstallationState.Uninstalling -> R.string.app_uninstalling
        AppInstallationState.Uninstalled -> R.string.app_uninstalled
        is InstallationPrompt.Cellular, is InstallationPrompt.Downgrade -> R.string.app_confirmation_required
        is AppInstallationState.Cancelled -> R.string.install_result_cancelled
        is AppInstallationState.Failed -> {
            Text(
                state.error.toUserMessage().resolveLocalizedText(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            InstallationErrorDetails(state.error)
            return
        }
    }
    Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun InstallationErrorDetails(installationError: AppError) {
    var errorDetailsVisible by remember(installationError) { mutableStateOf(false) }

    TextButton(onClick = { errorDetailsVisible = true }) {
        Text(stringResource(R.string.diagnostics_view_error_details))
    }
    if (errorDetailsVisible) {
        ErrorDetailsDialog(installationError.toDiagnosticIssue()) { errorDetailsVisible = false }
    }
}

@Composable
fun InstallationConfirmation(prompt: InstallationPrompt?, onAnswer: (InstallationAnswer) -> Unit) {
    if (prompt == null) return
    val approve = { onAnswer(InstallationAnswer(prompt, approved = true)) }
    val decline = { onAnswer(InstallationAnswer(prompt, approved = false)) }
    if (prompt is InstallationPrompt.Permission) {
        key(prompt) { InstallPermissionRequest(onReady = approve, onDenied = decline) }
        return
    }
    val installingOlderBuild = prompt is InstallationPrompt.Downgrade
    val title = if (installingOlderBuild) R.string.app_install_older else R.string.app_mobile_download
    val confirmAction = if (!installingOlderBuild) {
        R.string.action_download_once
    } else R.string.downloads_uninstall_and_install
    AlertDialog(
        onDismissRequest = decline,
        title = { Text(stringResource(title)) },
        text = { InstallationConfirmationMessage(prompt, installingOlderBuild) },
        confirmButton = {
            TextButton(onClick = approve) {
                Text(stringResource(confirmAction))
            }
        },
        dismissButton = {
            TextButton(onClick = decline) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun InstallationConfirmationMessage(
    prompt: InstallationPrompt,
    installingOlderBuild: Boolean,
) {
    Column {
        val build = prompt.build
        val number = stringResource(R.string.build_number_label, build.versionCode)
        Text(stringResource(R.string.build_account_track, build.storeAppName, number))
        Text(build.storeAppPackageId.packageName, style = MaterialTheme.typography.bodySmall)
        val warning = if (installingOlderBuild) R.string.downloads_downgrade_message else R.string.app_mobile_warning
        Text(stringResource(warning))
        if (prompt is InstallationPrompt.Cellular) {
            prompt.sizeBytes?.takeIf { it > 0 }?.let { size ->
                val formattedDownloadSize = Formatter.formatFileSize(LocalContext.current, size)
                Text(stringResource(R.string.build_known_download_size, formattedDownloadSize))
            }
        }
    }
}
