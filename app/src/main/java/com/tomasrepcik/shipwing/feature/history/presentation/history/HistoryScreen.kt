package com.tomasrepcik.shipwing.feature.history.presentation.history

import androidx.compose.foundation.layout.padding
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
import com.tomasrepcik.shipwing.core.model.InstallationAction
import com.tomasrepcik.shipwing.core.model.InstallationResult
import com.tomasrepcik.shipwing.core.model.InstallationAttempt
import com.tomasrepcik.shipwing.feature.history.presentation.history.components.HistoryEntries
import java.time.Instant

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onAction: (HistoryAction) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShipWingTopBar(stringResource(R.string.history_title))
        },
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.error != null -> ErrorScreen(
                error = state.error,
                title = stringResource(R.string.history_title),
                modifier = Modifier.padding(padding),
                actionLabel = stringResource(R.string.action_retry),
                onActionClick = { onAction(HistoryAction.RetryClicked) },
            )
            state.entries.isEmpty() -> EmptyState(
                title = stringResource(R.string.history_empty_title),
                message = stringResource(R.string.history_empty_message),
                modifier = Modifier.padding(padding),
            )
            else -> HistoryEntries(
                entries = state.entries,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
@Suppress("MagicNumber")
private fun HistoryPreview() {
    ShipWingTheme {
        HistoryScreen(
            HistoryUiState(
                isLoading = false,
                entries = listOf(
                    InstallationAttempt(
                        1,
                        StoreAppPackageId(AccountId("a"), "com.example.app"),
                        "Example",
                        "internal",
                        "Build 42",
                        42,
                        Instant.EPOCH,
                        InstallationAction.INSTALL,
                        InstallationResult.COMPLETED,
                        null,
                    ),
                ),
            ),
        )
    }
}
