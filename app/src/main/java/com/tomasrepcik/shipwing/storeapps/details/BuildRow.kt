package com.tomasrepcik.shipwing.storeapps.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.design.ShipWingSpacing
import com.tomasrepcik.shipwing.platform.design.resolveLocalizedText
import com.tomasrepcik.shipwing.storeapps.BuildState
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.manage.BuildAction
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun BuildRow(
    build: StoreAppBuild,
    state: ApplicationDetailsUiState,
    onAction: (ApplicationDetailsAction) -> Unit,
) {
    val button = state.installButtonFor(build)
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Column(
            Modifier.padding(vertical = if (button.isLatest) ShipWingSpacing.rowPadding else 16.dp),
            verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact),
        ) {
            BuildCompatibility(build)
            BuildAction(
                button = button,
                onInstall = { onAction(ApplicationDetailsAction.InstallClicked(build)) },
            ) {
                BuildVersion(build, button.isLatest, state.history)
            }
            if (build.id in state.history.downloadedBuilds) {
                SavedDownload(stringResource(R.string.saved_on_device), state.canRemoveDownload(build.id)) {
                    onAction(ApplicationDetailsAction.RemoveDownload(build.id))
                }
            }
            state.history.previousDownload(build)?.let { id ->
                SavedDownload(stringResource(R.string.saved_before_lane_known), state.canRemoveDownload(id)) {
                    onAction(ApplicationDetailsAction.RemoveDownload(id))
                }
            }
        }
    }
}

@Composable
private fun BuildVersion(build: StoreAppBuild, latest: Boolean, history: BuildHistory) {
    val number = stringResource(R.string.build_number_label, build.versionCode)
    Column(verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.detail)) {
        if (latest) {
            Text(
                stringResource(R.string.latest_build),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            build.releaseName.ifBlank { number },
            style = if (latest) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
        )
        if (build.releaseName.isNotBlank()) {
            Text(
                number,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withZone(ZoneId.systemDefault())
            .format(build.discoveredAt)
        Text(
            stringResource(R.string.build_first_seen, date),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BuildLane(build, history)
        if (build.isUnlisted) {
            Text(stringResource(R.string.build_unlisted), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun BuildLane(build: StoreAppBuild, history: BuildHistory) {
    val likely = history.likelyTrack(build)
    val label = when {
        likely != null -> stringResource(R.string.build_lane_likely, likely)
        build.isManualLookup -> stringResource(R.string.build_lane_unknown)
        build.track != history.track -> stringResource(R.string.app_lane, build.track)
        else -> return
    }
    Text(label, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun BuildCompatibility(build: StoreAppBuild) {
    val label = when {
        build.buildState == BuildState.INCOMPATIBLE -> R.string.build_state_incompatible
        build.buildState == BuildState.UNAVAILABLE -> R.string.build_state_unavailable
        else -> return
    }
    Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
    build.compatibilityMessage()?.let { message ->
        Text(message.resolveLocalizedText(), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SavedDownload(label: String, enabled: Boolean, onRemove: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                Icons.Outlined.DownloadDone,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onRemove, enabled = enabled) {
            Text(stringResource(R.string.app_remove_download))
        }
    }
}
