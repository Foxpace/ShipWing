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
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.AppTile
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.InfoRow
import com.tomasrepcik.shipwing.core.designsystem.SectionHeading
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.designsystem.StatusPill
import com.tomasrepcik.shipwing.core.designsystem.StatusTone
import com.tomasrepcik.shipwing.core.designsystem.localized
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
                title = stringResource(R.string.build_title),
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
                title = stringResource(R.string.build_unavailable_title),
                message = state.userMessage?.localized() ?: stringResource(R.string.build_unavailable_message),
                modifier = Modifier.padding(padding),
            )
        }
    }
    if (state.showCellularConfirmation) {
        val context = LocalContext.current
        val knownSize = state.build?.downloadSizeBytes?.let { bytes -> Formatter.formatFileSize(context, bytes) }
        AlertDialog(
            onDismissRequest = { onAction(BuildDetailsAction.CellularDownloadCancelled) },
            title = { Text(stringResource(R.string.build_download_mobile_title)) },
            text = {
                Text(
                    listOfNotNull(
                        knownSize?.let { size -> stringResource(R.string.build_known_download_size, size) },
                        stringResource(R.string.build_mobile_approval_message),
                    ).joinToString(" "),
                )
            },
            confirmButton = {
                TextButton(onClick = { onAction(BuildDetailsAction.CellularDownloadConfirmed) }) {
                    Text(stringResource(R.string.action_download_once))
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(BuildDetailsAction.CellularDownloadCancelled) }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun BuildDetailsContent(
    build: ReleaseBuild,
    isDownloading: Boolean,
    userMessage: UiText?,
    onDownload: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ShipWingSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
        ) {
            AppTile(build.applicationName)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact / 2),
            ) {
                Text(build.applicationName, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.build_account_track, build.accountLabel, build.track),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        ShipWingCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(ShipWingSpacing.screen),
                verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
            ) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(build.releaseName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    StatusPill(build.state.displayLabel(), build.state.statusTone())
                }
                InfoRow(stringResource(R.string.build_version), build.versionCode.toString())
                InfoRow(
                    stringResource(R.string.build_status),
                    build.lifecycleStatus.replaceFirstChar(Char::titlecase),
                )
                build.compatibilityExplanation?.let { explanation -> Text(explanation) }
            }
        }
        SectionHeading(stringResource(R.string.build_release_notes))
        val releaseNotesFallback = stringResource(R.string.build_no_release_notes)
        val releaseNotes = if (build.releaseNotes.isBlank() || build.releaseNotes == LEGACY_NO_RELEASE_NOTES) {
            releaseNotesFallback
        } else {
            build.releaseNotes
        }
        ShipWingCard(Modifier.fillMaxWidth()) {
            Text(releaseNotes, modifier = Modifier.padding(ShipWingSpacing.screen))
        }
        userMessage?.let { message -> Text(message.localized(), color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = onDownload,
            enabled = build.state != BuildState.INCOMPATIBLE && build.state != BuildState.UNAVAILABLE &&
                !isDownloading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (isDownloading) R.string.action_starting else R.string.action_download))
        }
    }
}

private const val LEGACY_NO_RELEASE_NOTES = "No release notes provided"

@Composable
private fun BuildState.displayLabel(): String = stringResource(
    when (this) {
        BuildState.AVAILABLE -> R.string.build_state_available
        BuildState.DOWNLOADING -> R.string.build_state_downloading
        BuildState.DOWNLOADED -> R.string.build_state_downloaded
        BuildState.INSTALLED -> R.string.build_state_installed
        BuildState.UPDATE -> R.string.build_state_update
        BuildState.REINSTALL -> R.string.build_state_reinstall
        BuildState.DOWNGRADE -> R.string.build_state_downgrade
        BuildState.INCOMPATIBLE -> R.string.build_state_incompatible
        BuildState.UNAVAILABLE -> R.string.build_state_unavailable
        BuildState.FAILED -> R.string.build_state_failed
    },
)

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
