package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.ErrorScreen
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.ApkSetDownload
import com.tomasrepcik.shipwing.core.model.ApkSetDownloadState
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.components.DownloadList
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.components.DowngradeConfirmation

@Composable
fun DownloadsScreen(
    state: DownloadsUiState,
    onAction: (DownloadsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val storageUsage = Formatter.formatShortFileSize(LocalContext.current, state.storageBytes)

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShipWingTopBar(
                title = stringResource(R.string.downloads_title),
                actions = {
                    Text(
                        text = storageUsage,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(end = ShipWingSpacing.screen),
                    )
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> LoadingState()
                state.error != null -> ErrorScreen(
                    error = state.error,
                    title = stringResource(R.string.downloads_title),
                    actionLabel = stringResource(R.string.action_retry),
                    onActionClick = { onAction(DownloadsAction.RetryClicked) },
                )
                state.downloads.isEmpty() -> EmptyState(
                    title = stringResource(R.string.downloads_empty_title),
                    message = stringResource(R.string.downloads_empty_message),
                )
                else -> DownloadList(
                    downloads = state.downloads,
                    onCancel = { downloadId ->
                        onAction(DownloadsAction.CancelClicked(downloadId))
                    },
                    onDelete = { downloadId ->
                        onAction(DownloadsAction.DeleteClicked(downloadId))
                    },
                    onInstall = { downloadId ->
                        onAction(DownloadsAction.InstallClicked(downloadId))
                    },
                )
            }
        }
    }

    if (state.pendingDowngradeId != null) {
        DowngradeConfirmation(
            onConfirm = { onAction(DownloadsAction.DowngradeConfirmed) },
            onDismiss = { onAction(DownloadsAction.DowngradeCancelled) },
        )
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
                    ApkSetDownload(
                        "download",
                        StoreAppPackageId(AccountId("a"), "com.example.app"),
                        "Example",
                        "internal",
                        42,
                        ApkSetDownloadState.DOWNLOADED,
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
