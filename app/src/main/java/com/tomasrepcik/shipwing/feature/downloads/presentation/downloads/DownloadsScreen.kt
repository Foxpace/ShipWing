@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.AppTile
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.designsystem.localized
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.DownloadState
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.components.DownloadCard

@Composable
fun DownloadsScreen(
    state: DownloadsUiState,
    onAction: (DownloadsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShipWingTopBar(
                stringResource(R.string.downloads_title),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ShipWingCard(
                Modifier.fillMaxWidth().padding(
                    horizontal = ShipWingSpacing.screen,
                    vertical = ShipWingSpacing.compact,
                ),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(ShipWingSpacing.screen),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTile(stringResource(R.string.downloads_protected_storage), icon = Icons.Outlined.Lock)
                    Text(
                        stringResource(R.string.downloads_protected_storage),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f).padding(start = ShipWingSpacing.item),
                    )
                    Text(
                        Formatter.formatShortFileSize(context, state.storageBytes),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            when {
                state.isLoading -> LoadingState()
                state.downloads.isEmpty() -> EmptyState(
                    title = stringResource(R.string.downloads_empty_title),
                    message = state.userMessage?.localized() ?: stringResource(R.string.downloads_empty_message),
                )
                else -> DownloadList(state.downloads, onAction)
            }
        }
    }
    if (state.pendingDowngradeId != null) {
        AlertDialog(
            onDismissRequest = { onAction(DownloadsAction.DowngradeCancelled) },
            title = { Text(stringResource(R.string.downloads_downgrade_title)) },
            text = {
                Text(
                    stringResource(R.string.downloads_downgrade_message),
                )
            },
            confirmButton = {
                Button(onClick = { onAction(DownloadsAction.DowngradeConfirmed) }) {
                    Text(stringResource(R.string.downloads_uninstall_and_install))
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(DownloadsAction.DowngradeCancelled) }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun DownloadList(downloads: List<DownloadRecord>, onAction: (DownloadsAction) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = ShipWingSpacing.screen,
            top = ShipWingSpacing.compact,
            end = ShipWingSpacing.screen,
            bottom = ShipWingSpacing.section,
        ),
        verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
    ) {
        items(downloads, key = DownloadRecord::id) { download ->
            DownloadCard(
                download = download,
                onDelete = { onAction(DownloadsAction.DeleteClicked(download.id)) },
                onInstall = { onAction(DownloadsAction.InstallClicked(download.id)) },
                modifier = Modifier,
            )
        }
    }
}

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
