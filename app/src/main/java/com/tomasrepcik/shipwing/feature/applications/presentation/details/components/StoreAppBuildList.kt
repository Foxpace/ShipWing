package com.tomasrepcik.shipwing.feature.applications.presentation.details.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.StoreAppBuild

@Composable
internal fun StoreAppBuildList(
    releases: List<StoreAppBuild>,
    onOpenBuild: (StoreAppBuild) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = ShipWingSpacing.screen,
            top = ShipWingSpacing.compact,
            end = ShipWingSpacing.screen,
            bottom = ShipWingSpacing.section,
        ),
        verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
    ) {
        items(releases, key = { release -> "${release.track}:${release.versionCode}" }) { release ->
            ShipWingCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onOpenBuild(release) },
            ) {
                Column(
                    Modifier.padding(ShipWingSpacing.screen),
                    verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact / 2),
                ) {
                    Text(release.releaseName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.details_track_version, release.track, release.versionCode),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(
                            R.string.details_lifecycle_state,
                            release.lifecycleStatus.replaceFirstChar(Char::titlecase),
                            release.buildState.displayLabel(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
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
