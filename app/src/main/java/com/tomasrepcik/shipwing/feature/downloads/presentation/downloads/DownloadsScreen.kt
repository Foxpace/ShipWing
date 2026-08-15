@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.DownloadState
import java.util.Locale

@Composable
fun DownloadsScreen(
    state: DownloadsUiState,
    onAction: (DownloadsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text("Downloads") }) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "Encrypted storage: ${formatBytes(state.storageBytes)}",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            when {
                state.isLoading -> LoadingState()
                state.downloads.isEmpty() -> EmptyState(
                    title = "No downloads",
                    message = state.userMessage ?: "Builds you download will appear here.",
                )
                else -> DownloadList(state.downloads, onAction)
            }
        }
    }
    if (state.pendingDowngradeId != null) {
        AlertDialog(
            onDismissRequest = { onAction(DownloadsAction.DowngradeCancelled) },
            title = { Text("Uninstall current app?") },
            text = {
                Text(
                    "Installing this older build requires uninstalling the current app. " +
                        "All locally stored app data may be deleted. ShipWing cannot undo this action.",
                )
            },
            confirmButton = {
                Button(onClick = { onAction(DownloadsAction.DowngradeConfirmed) }) { Text("Uninstall and install") }
            },
            dismissButton = {
                TextButton(onClick = { onAction(DownloadsAction.DowngradeCancelled) }) { Text("Cancel") }
            },
        )
    }
}

@Composable
@Suppress("CognitiveComplexMethod")
private fun DownloadList(downloads: List<DownloadRecord>, onAction: (DownloadsAction) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(downloads, key = DownloadRecord::id) { download ->
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(download.applicationName, style = MaterialTheme.typography.titleMedium)
                            Text("${download.track} • version ${download.versionCode}")
                            Text(download.state.name.lowercase())
                        }
                        IconButton(onClick = { onAction(DownloadsAction.DeleteClicked(download.id)) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete download")
                        }
                    }
                    if (download.state == DownloadState.DOWNLOADING) {
                        val progress = download.totalBytes?.takeIf { total -> total > 0 }?.let { total ->
                            download.bytesDownloaded.toFloat() / total.toFloat()
                        }
                        if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth()) else {
                            LinearProgressIndicator({ progress }, Modifier.fillMaxWidth())
                        }
                    }
                    download.failureMessage?.let { message -> Text(message, color = MaterialTheme.colorScheme.error) }
                    if (download.state == DownloadState.DOWNLOADED) {
                        Button(
                            onClick = { onAction(DownloadsAction.InstallClicked(download.id)) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Install")
                        }
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= GIBIBYTE -> String.format(Locale.ROOT, "%.1f GiB", bytes.toDouble() / GIBIBYTE)
    bytes >= MEBIBYTE -> String.format(Locale.ROOT, "%.1f MiB", bytes.toDouble() / MEBIBYTE)
    else -> String.format(Locale.ROOT, "%.1f KiB", bytes.toDouble() / KIBIBYTE)
}

private const val KIBIBYTE = 1024L
private const val MEBIBYTE = KIBIBYTE * 1024
private const val GIBIBYTE = MEBIBYTE * 1024

@Preview(showBackground = true)
@Composable
@Suppress("MagicNumber")
private fun DownloadsPreview() {
    ShipWingTheme {
        DownloadsScreen(
            DownloadsUiState(
                isLoading = false,
                downloads = listOf(
                    DownloadRecord(
                        "download",
                        AppIdentity(AccountId("a"), "com.example.app"),
                        "Example",
                        "internal",
                        42,
                        DownloadState.DOWNLOADED,
                        1024,
                        1024,
                        null,
                        null,
                    ),
                ),
                storageBytes = 1024,
            ),
            onAction = {},
        )
    }
}
