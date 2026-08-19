@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.applications.presentation.build

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.TrackType
import java.time.Instant

@Composable
fun BuildDetailsScreen(
    state: BuildDetailsUiState,
    onAction: (BuildDetailsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Build details") },
                navigationIcon = {
                    IconButton(onClick = { onAction(BuildDetailsAction.BackClicked) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.build != null -> BuildDetailsContent(
                build = state.build,
                isDownloading = state.isDownloading,
                userMessage = state.userMessage,
                onDownload = { onAction(BuildDetailsAction.DownloadClicked) },
                modifier = Modifier.padding(padding),
            )
            else -> Text(state.userMessage ?: "Build unavailable", modifier = Modifier.padding(padding).padding(24.dp))
        }
    }
    if (state.showCellularConfirmation) {
        val context = LocalContext.current
        val knownSize = state.build?.downloadSizeBytes?.let { bytes -> Formatter.formatFileSize(context, bytes) }
        AlertDialog(
            onDismissRequest = { onAction(BuildDetailsAction.CellularDownloadCancelled) },
            title = { Text("Download over mobile data?") },
            text = {
                Text(
                    listOfNotNull(
                        knownSize?.let { size -> "Known download size: $size." },
                        "This one-time approval applies only to this build download.",
                    ).joinToString(" "),
                )
            },
            confirmButton = {
                TextButton(onClick = { onAction(BuildDetailsAction.CellularDownloadConfirmed) }) {
                    Text("Download once")
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(BuildDetailsAction.CellularDownloadCancelled) }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun BuildDetailsContent(
    build: ReleaseBuild,
    isDownloading: Boolean,
    userMessage: String?,
    onDownload: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(build.applicationName, style = MaterialTheme.typography.headlineSmall)
        Text("${build.accountLabel} • ${build.track}")
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(build.releaseName, style = MaterialTheme.typography.titleLarge)
                Text("Version code ${build.versionCode}")
                Text("Status ${build.lifecycleStatus}")
                Text("Compatibility ${build.state.name.lowercase()}")
                build.compatibilityExplanation?.let { explanation -> Text(explanation) }
            }
        }
        Text("Release notes", style = MaterialTheme.typography.titleMedium)
        Text(build.releaseNotes)
        userMessage?.let { message -> Text(message, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = onDownload,
            enabled = build.state != BuildState.INCOMPATIBLE && build.state != BuildState.UNAVAILABLE &&
                !isDownloading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (isDownloading) "Starting…" else "Download")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BuildDetailsPreview() {
    val build = ReleaseBuild(
        AppIdentity(AccountId("a"), "com.example.app"),
        "QA",
        "Example",
        "internal",
        TrackType.INTERNAL,
        "Internal 42",
        42,
        "completed",
        BuildState.AVAILABLE,
        null,
        "No release notes provided",
        null,
        listOf("https://example.invalid/apk"),
        Instant.EPOCH,
    )
    ShipWingTheme { BuildDetailsScreen(BuildDetailsUiState(isLoading = false, build = build), onAction = {}) }
}
