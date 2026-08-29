package com.tomasrepcik.shipwing.feature.applications.presentation.build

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
import com.tomasrepcik.shipwing.feature.applications.presentation.build.components.BuildDetailsContent
import com.tomasrepcik.shipwing.feature.applications.presentation.build.components.CellularDownloadConfirmation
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
            state.error != null -> ErrorScreen(
                error = state.error,
                title = stringResource(R.string.build_unavailable_title),
                modifier = Modifier.padding(padding),
                actionLabel = stringResource(R.string.action_retry),
                onActionClick = { onAction(BuildDetailsAction.RetryClicked) },
            )
            state.build != null -> BuildDetailsContent(
                build = state.build,
                isDownloading = state.isDownloading,
                onDownload = { onAction(BuildDetailsAction.DownloadClicked) },
                modifier = Modifier.padding(padding),
            )
            else -> EmptyState(
                title = stringResource(R.string.build_unavailable_title),
                message = stringResource(R.string.build_unavailable_message),
                modifier = Modifier.padding(padding),
            )
        }
    }

    if (state.showCellularConfirmation) {
        CellularDownloadConfirmation(
            downloadSizeBytes = state.build?.downloadSizeBytes,
            onConfirm = { onAction(BuildDetailsAction.CellularDownloadConfirmed) },
            onDismiss = { onAction(BuildDetailsAction.CellularDownloadCancelled) },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BuildDetailsPreview() {
    val build = StoreAppBuild(
        StoreAppPackageId(AccountId("a"), "com.example.app"),
        "QA",
        "Example",
        "internal",
        TrackType.INTERNAL,
        "Internal 42",
        42,
        "completed",
        BuildState.AVAILABLE,
        null,
        "",
        null,
        listOf("https://example.invalid/apk"),
        Instant.EPOCH,
    )
    ShipWingTheme {
        BuildDetailsScreen(
            BuildDetailsUiState(isLoading = false, build = build),
            onAction = {},
        )
    }
}
