@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.history.presentation.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.InstallAction
import com.tomasrepcik.shipwing.core.model.InstallResult
import com.tomasrepcik.shipwing.core.model.InstallationHistory
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(state: HistoryUiState, modifier: Modifier = Modifier) {
    Scaffold(modifier = modifier, topBar = { TopAppBar(title = { Text("History") }) }) { padding ->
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
private fun HistoryEmptyState(userMessage: String?, modifier: Modifier) {
    EmptyState(
        title = "No installation history",
        message = userMessage ?: "Completed, failed, and cancelled attempts appear here.",
        modifier = modifier,
    )
}

@Composable
private fun HistoryEntries(entries: List<InstallationHistory>, modifier: Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(entries, key = InstallationHistory::id) { entry -> HistoryEntryCard(entry) }
    }
}

@Composable
private fun HistoryEntryCard(entry: InstallationHistory) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(entry.applicationName, style = MaterialTheme.typography.titleMedium)
            Text("${entry.action.name.lowercase()} • ${entry.result.name.lowercase()}")
            Text("${entry.track} • version ${entry.versionCode}")
            Text(HISTORY_TIME_FORMAT.format(entry.timestamp.atZone(ZoneId.systemDefault())))
            entry.safeDiagnostic?.let { diagnostic ->
                Text(diagnostic, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private val HISTORY_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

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
