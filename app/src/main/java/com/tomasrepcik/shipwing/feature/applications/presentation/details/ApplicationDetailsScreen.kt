@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.applications.presentation.details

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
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
import com.tomasrepcik.shipwing.core.designsystem.StatusPill
import com.tomasrepcik.shipwing.core.designsystem.StatusTone
import com.tomasrepcik.shipwing.core.designsystem.localized
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.NotificationOverride
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.TrackType
import java.time.Instant

@Composable
fun ApplicationDetailsScreen(
    state: ApplicationDetailsUiState,
    onAction: (ApplicationDetailsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShipWingTopBar(
                title = stringResource(R.string.details_title),
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = { onAction(ApplicationDetailsAction.BackClicked) },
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
                    horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
                ) {
                    AppTile(state.packageName.substringAfterLast('.'))
                    Text(
                        state.packageName,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPill(
                        state.installedVersionCode?.let { version ->
                            stringResource(R.string.details_installed_version, version)
                        } ?: stringResource(R.string.applications_filter_not_installed),
                        if (state.installedVersionCode == null) StatusTone.NEUTRAL else StatusTone.SUCCESS,
                    )
                }
            }
            NotificationRules(state, onAction)
            Row(
                modifier = Modifier.fillMaxWidth().padding(
                    horizontal = ShipWingSpacing.screen,
                    vertical = ShipWingSpacing.compact,
                ),
                horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = state.versionLookup,
                    onValueChange = { value -> onAction(ApplicationDetailsAction.VersionLookupChanged(value)) },
                    label = { Text(stringResource(R.string.details_version_code)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { onAction(ApplicationDetailsAction.LookupClicked) }) {
                    Text(stringResource(R.string.action_look_up))
                }
            }
            state.lookupMessage?.let { message ->
                Text(
                    message.localized(),
                    modifier = Modifier.padding(horizontal = ShipWingSpacing.screen),
                )
            }
            when {
                state.isLoading -> LoadingState(Modifier.weight(1f))
                state.releases.isEmpty() -> EmptyState(
                    title = stringResource(R.string.details_empty_title),
                    message = state.userMessage?.localized() ?: stringResource(R.string.details_empty_message),
                    modifier = Modifier.weight(1f),
                )
                else -> ReleaseList(state.releases, onAction, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NotificationRules(
    state: ApplicationDetailsUiState,
    onAction: (ApplicationDetailsAction) -> Unit,
) {
    val notifications = state.applicationNotifications
    ShipWingCard(
        Modifier.fillMaxWidth().padding(
            horizontal = ShipWingSpacing.screen,
            vertical = ShipWingSpacing.compact,
        ),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(ShipWingSpacing.screen),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.details_notification_override),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        stringResource(R.string.details_notification_override_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = notifications.override == NotificationOverride.CUSTOM,
                    onCheckedChange = { enabled ->
                        onAction(
                            ApplicationDetailsAction.NotificationOverrideChanged(
                                if (enabled) {
                                    NotificationOverride.CUSTOM
                                } else {
                                    NotificationOverride.INHERIT_GLOBAL
                                },
                            ),
                        )
                    },
                    modifier = Modifier.padding(start = ShipWingSpacing.item),
                )
            }
            if (notifications.override == NotificationOverride.CUSTOM) {
                Column(Modifier.fillMaxWidth().padding(horizontal = ShipWingSpacing.screen)) {
                    NotificationRuleSwitch(
                        stringResource(R.string.track_internal_short),
                        notifications.rules.internal.isEnabled,
                    ) { enabled ->
                        onAction(
                            ApplicationDetailsAction.TrackNotificationChanged(
                                TrackType.INTERNAL,
                                NotificationStatus.from(enabled),
                            ),
                        )
                    }
                    NotificationRuleSwitch(
                        stringResource(R.string.track_closed_short),
                        notifications.rules.closed.isEnabled,
                    ) { enabled ->
                        onAction(
                            ApplicationDetailsAction.TrackNotificationChanged(
                                TrackType.CLOSED,
                                NotificationStatus.from(enabled),
                            ),
                        )
                    }
                    NotificationRuleSwitch(
                        stringResource(R.string.track_open_short),
                        notifications.rules.open.isEnabled,
                    ) { enabled ->
                        onAction(
                            ApplicationDetailsAction.TrackNotificationChanged(
                                TrackType.OPEN,
                                NotificationStatus.from(enabled),
                            ),
                        )
                    }
                    NotificationRuleSwitch(
                        stringResource(R.string.track_production),
                        notifications.rules.production.isEnabled,
                    ) { enabled ->
                        onAction(
                            ApplicationDetailsAction.TrackNotificationChanged(
                                TrackType.PRODUCTION,
                                NotificationStatus.from(enabled),
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRuleSwitch(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChanged)
    }
}

@Composable
private fun ReleaseList(
    releases: List<ReleaseBuild>,
    onAction: (ApplicationDetailsAction) -> Unit,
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
                onClick = { onAction(ApplicationDetailsAction.BuildClicked(release)) },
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
                            release.state.displayLabel(),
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

@Preview(showBackground = true)
@Composable
private fun ApplicationDetailsPreview() {
    val build = ReleaseBuild(
        identity = AppIdentity(AccountId("a"), "com.example.app"),
        accountLabel = "QA",
        applicationName = "Example",
        track = "internal",
        trackType = TrackType.INTERNAL,
        releaseName = "Internal 42",
        versionCode = 42,
        lifecycleStatus = "completed",
        state = BuildState.AVAILABLE,
        compatibilityExplanation = null,
        releaseNotes = "Stability fixes",
        downloadSizeBytes = null,
        artifactUrls = emptyList(),
        discoveredAt = Instant.EPOCH,
    )
    ShipWingTheme {
        ApplicationDetailsScreen(
            ApplicationDetailsUiState(
                packageName = build.identity.packageName,
                isLoading = false,
                releases = listOf(build),
            ),
            onAction = {},
        )
    }
}
