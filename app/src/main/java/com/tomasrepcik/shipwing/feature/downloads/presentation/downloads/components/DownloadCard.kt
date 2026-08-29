package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.model.ApkSetDownload
import com.tomasrepcik.shipwing.core.model.ApkSetDownloadState
import com.tomasrepcik.shipwing.core.designsystem.AppTile
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.StatusPill
import com.tomasrepcik.shipwing.core.designsystem.StatusTone

@Composable
fun DownloadCard(
    download: ApkSetDownload,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ShipWingCard(modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(ShipWingSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
            ) {
                AppTile(download.storeAppName)
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact / 2),
                ) {
                    Text(download.storeAppName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.details_track_version, download.track, download.versionCode),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusPill(download.state.displayLabel(), download.state.statusTone())
                }
                DownloadRemovalButton(download.state, onCancel, onDelete)
            }
            if (download.state == ApkSetDownloadState.DOWNLOADING) DownloadProgress(download)
            download.failureMessage?.let { message ->
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (download.state == ApkSetDownloadState.DOWNLOADED) {
                Button(onClick = onInstall, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_install))
                }
            }
        }
    }
}

@Composable
private fun DownloadRemovalButton(
    state: ApkSetDownloadState,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    val isActive = state != ApkSetDownloadState.DOWNLOADED
    val onClick = if (isActive) onCancel else onDelete
    val icon = if (isActive) Icons.Default.Close else Icons.Default.Delete
    val description = stringResource(if (isActive) R.string.action_cancel else R.string.downloads_delete)
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = description)
    }
}

@Composable
private fun ApkSetDownloadState.displayLabel(): String = stringResource(
    when (this) {
        ApkSetDownloadState.QUEUED -> R.string.download_state_queued
        ApkSetDownloadState.DOWNLOADING -> R.string.download_state_downloading
        ApkSetDownloadState.DOWNLOADED -> R.string.download_state_downloaded
        ApkSetDownloadState.FAILED -> R.string.download_state_failed
    },
)

private fun ApkSetDownloadState.statusTone(): StatusTone = when (this) {
    ApkSetDownloadState.QUEUED, ApkSetDownloadState.DOWNLOADING -> StatusTone.ACCENT
    ApkSetDownloadState.DOWNLOADED -> StatusTone.SUCCESS
    ApkSetDownloadState.FAILED -> StatusTone.ERROR
}

@Composable
private fun DownloadProgress(download: ApkSetDownload) {
    val totalBytes = download.totalBytes?.takeIf { total -> total > 0 }
    val progress = totalBytes?.let { total -> download.bytesDownloaded.toFloat() / total.toFloat() }
    if (progress == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator({ progress }, Modifier.fillMaxWidth())
    }
}
