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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.AppTile
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.designsystem.StatusPill
import com.tomasrepcik.shipwing.core.designsystem.StatusTone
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
                title = "App releases",
                subtitle = state.packageName,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = { onAction(ApplicationDetailsAction.BackClicked) },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ShipWingCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppTile(state.packageName.substringAfterLast('.'))
                    Text(
                        state.packageName,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPill(
                        state.installedVersionCode?.let { version -> "v$version" } ?: "Not installed",
                        if (state.installedVersionCode == null) StatusTone.NEUTRAL else StatusTone.SUCCESS,
                    )
                }
            }
            NotificationRules(state, onAction)
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = state.versionLookup,
                    onValueChange = { value -> onAction(ApplicationDetailsAction.VersionLookupChanged(value)) },
                    label = { Text("Version code") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { onAction(ApplicationDetailsAction.LookupClicked) }) { Text("Look up") }
            }
            state.lookupMessage?.let { message ->
                Text(message, modifier = Modifier.padding(horizontal = 16.dp))
            }
            when {
                state.isLoading -> LoadingState()
                state.releases.isEmpty() -> EmptyState(
                    title = "No releases",
                    message = state.userMessage ?: "Refresh metadata or look up a version code.",
                )
                else -> ReleaseList(state.releases, onAction)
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
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Notification override", style = MaterialTheme.typography.titleMedium)
            Text("Use track rules specific to this application.", style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = notifications.override == NotificationOverride.CUSTOM,
            onCheckedChange = { enabled ->
                onAction(
                    ApplicationDetailsAction.NotificationOverrideChanged(
                        if (enabled) NotificationOverride.CUSTOM else NotificationOverride.INHERIT_GLOBAL,
                    ),
                )
            },
        )
    }
    if (notifications.override == NotificationOverride.CUSTOM) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            NotificationRuleSwitch("Internal", notifications.rules.internal.isEnabled) { enabled ->
                onAction(
                    ApplicationDetailsAction.TrackNotificationChanged(
                        TrackType.INTERNAL,
                        NotificationStatus.from(enabled),
                    ),
                )
            }
            NotificationRuleSwitch("Closed", notifications.rules.closed.isEnabled) { enabled ->
                onAction(
                    ApplicationDetailsAction.TrackNotificationChanged(
                        TrackType.CLOSED,
                        NotificationStatus.from(enabled),
                    ),
                )
            }
            NotificationRuleSwitch("Open", notifications.rules.open.isEnabled) { enabled ->
                onAction(
                    ApplicationDetailsAction.TrackNotificationChanged(
                        TrackType.OPEN,
                        NotificationStatus.from(enabled),
                    ),
                )
            }
            NotificationRuleSwitch("Production", notifications.rules.production.isEnabled) { enabled ->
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
private fun ReleaseList(releases: List<ReleaseBuild>, onAction: (ApplicationDetailsAction) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(releases, key = { release -> "${release.track}:${release.versionCode}" }) { release ->
            ShipWingCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onAction(ApplicationDetailsAction.BuildClicked(release)) },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(release.releaseName, style = MaterialTheme.typography.titleMedium)
                    Text("${release.track} • version ${release.versionCode}")
                    Text("${release.lifecycleStatus} • ${release.state.name.lowercase()}")
                }
            }
        }
    }
}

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
