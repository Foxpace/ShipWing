package com.tomasrepcik.shipwing.feature.applications.presentation.build.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.AppTile
import com.tomasrepcik.shipwing.core.designsystem.InfoRow
import com.tomasrepcik.shipwing.core.designsystem.SectionHeading
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.StatusPill
import com.tomasrepcik.shipwing.core.designsystem.StatusTone
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.StoreAppBuild

@Composable
internal fun BuildDetailsContent(
    build: StoreAppBuild,
    isDownloading: Boolean,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ShipWingSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
    ) {
        StoreAppBuildSummary(build)
        BuildSummaryCard(build)
        BuildReleaseNotes(build.releaseNotes)
        Button(
            onClick = onDownload,
            enabled = build.buildState != BuildState.INCOMPATIBLE &&
                build.buildState != BuildState.UNAVAILABLE &&
                !isDownloading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (isDownloading) R.string.action_starting else R.string.action_download))
        }
    }
}

@Composable
private fun StoreAppBuildSummary(build: StoreAppBuild) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
    ) {
        AppTile(build.storeAppName)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact / 2),
        ) {
            Text(build.storeAppName, style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.build_account_track, build.accountLabel, build.track),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BuildSummaryCard(build: StoreAppBuild) {
    ShipWingCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(ShipWingSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    build.releaseName,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(build.buildState.displayLabel(), build.buildState.statusTone())
            }
            InfoRow(stringResource(R.string.build_version), build.versionCode.toString())
            InfoRow(
                stringResource(R.string.build_status),
                build.lifecycleStatus.replaceFirstChar(Char::titlecase),
            )
            build.compatibilityExplanation?.let { explanation ->
                Text(explanation)
            }
        }
    }
}

@Composable
private fun BuildReleaseNotes(releaseNotes: String) {
    SectionHeading(stringResource(R.string.build_release_notes))
    val displayedReleaseNotes = releaseNotes.ifBlank {
        stringResource(R.string.build_no_release_notes)
    }
    ShipWingCard(Modifier.fillMaxWidth()) {
        Text(displayedReleaseNotes, modifier = Modifier.padding(ShipWingSpacing.screen))
    }
}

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
