@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.history.presentation.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.designsystem.StatusPill
import com.tomasrepcik.shipwing.core.designsystem.StatusTone
import com.tomasrepcik.shipwing.core.designsystem.localized
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.InstallAction
import com.tomasrepcik.shipwing.core.model.InstallResult
import com.tomasrepcik.shipwing.core.model.InstallationHistory
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun HistoryScreen(state: HistoryUiState, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShipWingTopBar(
                stringResource(R.string.history_title),
            )
        },
    ) { padding ->
        when {
            state.isLoading -> HistoryLoadingState(Modifier.padding(padding))
            state.entries.isEmpty() -> HistoryEmptyState(state.userMessage, Modifier.padding(padding))
            else -> HistoryEntries(state.entries, Modifier.padding(padding))
        }
    }
}

@Composable
private fun HistoryLoadingState(modifier: Modifier) {
    LoadingState(modifier)
}

@Composable
private fun HistoryEmptyState(userMessage: UiText?, modifier: Modifier) {
    EmptyState(
        title = stringResource(R.string.history_empty_title),
        message = userMessage?.localized() ?: stringResource(R.string.history_empty_message),
        modifier = modifier,
    )
}

@Composable
private fun HistoryEntries(entries: List<InstallationHistory>, modifier: Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ShipWingSpacing.screen,
            top = ShipWingSpacing.compact,
            end = ShipWingSpacing.screen,
            bottom = ShipWingSpacing.section,
        ),
        verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
    ) {
        items(entries, key = InstallationHistory::id) { entry -> HistoryEntryCard(entry) }
    }
}

@Composable
private fun HistoryEntryCard(entry: InstallationHistory) {
    ShipWingCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(ShipWingSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
            ) {
                Text(
                    entry.applicationName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(
                    entry.result.displayLabel(),
                    if (entry.result == InstallResult.COMPLETED) StatusTone.SUCCESS else StatusTone.ERROR,
                )
            }
            Text(
                stringResource(
                    R.string.history_entry_summary,
                    entry.action.displayLabel(),
                    entry.track,
                    entry.versionCode,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                historyTimeFormat().format(entry.timestamp.atZone(ZoneId.systemDefault())),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            entry.safeDiagnostic?.let { diagnostic ->
                Text(diagnostic, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun InstallResult.displayLabel(): String = stringResource(
    when (this) {
        InstallResult.COMPLETED -> R.string.install_result_completed
        InstallResult.CANCELLED -> R.string.install_result_cancelled
        InstallResult.FAILED -> R.string.install_result_failed
    },
)

@Composable
private fun InstallAction.displayLabel(): String = stringResource(
    when (this) {
        InstallAction.INSTALL -> R.string.install_action_install
        InstallAction.UPDATE -> R.string.install_action_update
        InstallAction.REINSTALL -> R.string.install_action_reinstall
        InstallAction.DOWNGRADE -> R.string.install_action_downgrade
    },
)

private fun historyTimeFormat(): DateTimeFormatter = DateTimeFormatter
    .ofLocalizedDateTime(FormatStyle.MEDIUM)
    .withLocale(Locale.getDefault())

@Preview(showBackground = true)
@Composable
@Suppress("MagicNumber")
private fun HistoryPreview() {
    ShipWingTheme {
        HistoryScreen(
            HistoryUiState(
                isLoading = false,
                entries = listOf(
                    InstallationHistory(
                        1,
                        AppIdentity(AccountId("a"), "com.example.app"),
                        "Example",
                        "internal",
                        "Build 42",
                        42,
                        Instant.EPOCH,
                        InstallAction.INSTALL,
                        InstallResult.COMPLETED,
                        null,
                        null,
                    ),
                ),
            ),
        )
    }
}
