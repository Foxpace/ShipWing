package com.tomasrepcik.shipwing.storeapps.build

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
import com.tomasrepcik.shipwing.platform.design.EmptyState
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.platform.design.LoadingState
import com.tomasrepcik.shipwing.platform.design.ShipWingTheme
import com.tomasrepcik.shipwing.platform.design.ShipWingTopBar
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.BuildState
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.storeapps.build.BuildDetailsContent
import com.tomasrepcik.shipwing.storeapps.build.CellularDownloadConfirmation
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
