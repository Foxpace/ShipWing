@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.applications.presentation.build

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.AppTile
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.InfoRow
import com.tomasrepcik.shipwing.core.designsystem.SectionHeading
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.designsystem.StatusPill
import com.tomasrepcik.shipwing.core.designsystem.StatusTone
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShipWingTopBar(
                title = "Build details",
                subtitle = state.build?.track,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = { onAction(BuildDetailsAction.BackClicked) },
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
            else -> EmptyState(
                title = "Build unavailable",
                message = state.userMessage ?: "This build could not be loaded.",
                modifier = Modifier.padding(padding),
            )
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
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AppTile(build.applicationName)
        Text(build.applicationName, style = MaterialTheme.typography.headlineSmall)
        Text("${build.accountLabel} • ${build.track}")
        ShipWingCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(build.releaseName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    StatusPill(build.state.displayLabel(), build.state.statusTone())
                }
                InfoRow("Version", build.versionCode.toString())
                InfoRow("Status", build.lifecycleStatus.replaceFirstChar(Char::titlecase))
                build.compatibilityExplanation?.let { explanation -> Text(explanation) }
            }
        }
        SectionHeading("Release notes")
        ShipWingCard(Modifier.fillMaxWidth()) {
            Text(build.releaseNotes, modifier = Modifier.padding(18.dp))
        }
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

private fun BuildState.displayLabel(): String = name.lowercase().replaceFirstChar(Char::titlecase)

private fun BuildState.statusTone(): StatusTone = when (this) {
    BuildState.AVAILABLE, BuildState.UPDATE -> StatusTone.ACCENT
    BuildState.DOWNLOADED, BuildState.INSTALLED -> StatusTone.SUCCESS
    BuildState.DOWNLOADING, BuildState.REINSTALL, BuildState.DOWNGRADE -> StatusTone.WARNING
    BuildState.INCOMPATIBLE, BuildState.UNAVAILABLE, BuildState.FAILED -> StatusTone.ERROR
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
