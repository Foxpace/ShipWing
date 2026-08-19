package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.DownloadState

@Composable
fun DownloadCard(
    download: DownloadRecord,
    onDelete: () -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(download.applicationName, style = MaterialTheme.typography.titleMedium)
                    Text("${download.track} • version ${download.versionCode}")
                    Text(download.state.name.lowercase())
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete download")
                }
            }
            if (download.state == DownloadState.DOWNLOADING) DownloadProgress(download)
            download.failureMessage?.let { message -> Text(message, color = MaterialTheme.colorScheme.error) }
            if (download.state == DownloadState.DOWNLOADED) {
                Button(onClick = onInstall, modifier = Modifier.fillMaxWidth()) { Text("Install") }
            }
        }
    }
}

@Composable
private fun DownloadProgress(download: DownloadRecord) {
    val totalBytes = download.totalBytes?.takeIf { total -> total > 0 }
    val progress = totalBytes?.let { total -> download.bytesDownloaded.toFloat() / total.toFloat() }
    if (progress == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator({ progress }, Modifier.fillMaxWidth())
    }
}
