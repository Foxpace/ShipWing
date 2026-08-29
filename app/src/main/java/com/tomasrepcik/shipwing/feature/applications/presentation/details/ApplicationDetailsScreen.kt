package com.tomasrepcik.shipwing.feature.applications.presentation.details

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.ErrorScreen
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.applications.presentation.details.components.StoreAppNotificationSettings
import com.tomasrepcik.shipwing.feature.applications.presentation.details.components.StoreAppPackageSummary
import com.tomasrepcik.shipwing.feature.applications.presentation.details.components.StoreAppBuildList
import com.tomasrepcik.shipwing.feature.applications.presentation.details.components.VersionLookup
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
            StoreAppPackageSummary(
                packageName = state.packageName,
                installedVersionCode = state.installedVersionCode,
            )
            StoreAppNotificationSettings(
                notifications = state.applicationNotifications,
                onOverrideChange = { notificationOverride ->
                    onAction(ApplicationDetailsAction.NotificationOverrideChanged(notificationOverride))
                },
                onTrackChange = { trackType, notificationStatus ->
                    onAction(
                        ApplicationDetailsAction.TrackNotificationChanged(
                            trackType = trackType,
                            status = notificationStatus,
                        ),
                    )
                },
            )
            VersionLookup(
                versionCodeInput = state.versionLookup,
                lookupMessage = state.lookupMessage,
                onVersionCodeInputChange = { versionCodeInput ->
                    onAction(ApplicationDetailsAction.VersionLookupChanged(versionCodeInput))
                },
                onLookup = { onAction(ApplicationDetailsAction.LookupClicked) },
            )
            when {
                state.isLoading -> LoadingState(Modifier.weight(1f))
                state.error != null -> ErrorScreen(
                    error = state.error,
                    title = stringResource(R.string.details_title),
                    modifier = Modifier.weight(1f),
                    actionLabel = stringResource(R.string.action_retry),
                    onActionClick = { onAction(ApplicationDetailsAction.RetryClicked) },
                )
                state.releases.isEmpty() -> EmptyState(
                    title = stringResource(R.string.details_empty_title),
                    message = stringResource(R.string.details_empty_message),
                    modifier = Modifier.weight(1f),
                )
                else -> StoreAppBuildList(
                    releases = state.releases,
                    onOpenBuild = { storeAppBuild ->
                        onAction(ApplicationDetailsAction.BuildClicked(storeAppBuild))
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ApplicationDetailsPreview() {
    val build = StoreAppBuild(
        storeAppPackageId = StoreAppPackageId(AccountId("a"), "com.example.app"),
        accountLabel = "QA",
        storeAppName = "Example",
        track = "internal",
        trackType = TrackType.INTERNAL,
        releaseName = "Internal 42",
        versionCode = 42,
        lifecycleStatus = "completed",
        buildState = BuildState.AVAILABLE,
        compatibilityExplanation = null,
        releaseNotes = "Stability fixes",
        downloadSizeBytes = null,
        apkDownloadUrls = emptyList(),
        discoveredAt = Instant.EPOCH,
    )
    ShipWingTheme {
        ApplicationDetailsScreen(
            ApplicationDetailsUiState(
                packageName = build.storeAppPackageId.packageName,
                isLoading = false,
                releases = listOf(build),
            ),
            onAction = {},
        )
    }
}
