package com.tomasrepcik.shipwing.diagnostics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.design.ErrorDetailsDialog
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.platform.design.LoadingState
import com.tomasrepcik.shipwing.platform.design.ShipWingCard
import com.tomasrepcik.shipwing.platform.design.ShipWingSpacing
import com.tomasrepcik.shipwing.platform.design.ShipWingTheme
import com.tomasrepcik.shipwing.platform.design.ShipWingTopBar
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun DiagnosticsScreen(state: DiagnosticsUiState, onAction: (DiagnosticsAction) -> Unit) {
    Scaffold(
        topBar = {
            ShipWingTopBar(
                title = stringResource(R.string.diagnostics_title),
                navigationIcon = Icons.AutoMirrored.Outlined.ArrowBack,
                onNavigationClick = { onAction(DiagnosticsAction.BackClicked) },
            )
        },
    ) { padding ->
        DiagnosticsContent(state, onAction, Modifier.padding(padding))
    }
    SelectedDiagnosticIssue(state, onAction)
}

@Composable
private fun DiagnosticsContent(
    state: DiagnosticsUiState,
    onAction: (DiagnosticsAction) -> Unit,
    modifier: Modifier,
) {
    when {
        state.isLoading -> LoadingState(modifier)
        state.error != null -> ErrorScreen(
            error = state.error,
            title = stringResource(R.string.diagnostics_title),
            modifier = modifier,
            actionLabel = stringResource(R.string.action_retry),
            onActionClick = { onAction(DiagnosticsAction.RetryClicked) },
        )
        else -> DiagnosticIssueList(state.issues, onAction, modifier)
    }
}

@Composable
private fun SelectedDiagnosticIssue(
    state: DiagnosticsUiState,
    onAction: (DiagnosticsAction) -> Unit,
) {
    val selectedIssue = state.selectedIssue ?: return
    ErrorDetailsDialog(selectedIssue.issue) { onAction(DiagnosticsAction.DetailsDismissed) }
}

@Composable
private fun DiagnosticIssueList(
    issues: List<SavedDiagnosticIssue>,
    onAction: (DiagnosticsAction) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(ShipWingSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.screen),
    ) {
        item {
            Text(
                stringResource(R.string.diagnostics_retention),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = ShipWingSpacing.compact),
            )
        }
        if (issues.isEmpty()) item {
            Text(stringResource(R.string.diagnostics_empty), style = MaterialTheme.typography.bodyLarge)
        }
        items(issues, key = SavedDiagnosticIssue::id) { savedIssue ->
            DiagnosticIssueCard(savedIssue) { onAction(DiagnosticsAction.IssueClicked(savedIssue.id)) }
        }
    }
}

@Composable
private fun DiagnosticIssueCard(saved: SavedDiagnosticIssue, onClick: () -> Unit) {
    val title = if (saved.issue.code == AppErrorCode.FORBIDDEN) {
        R.string.diagnostics_access_denied
    } else {
        R.string.diagnostics_operation_failed
    }
    ShipWingCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(ShipWingSpacing.screen),
            horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(24.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    formatDiagnosticTime(saved.recordedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val httpStatus = saved.issue.context["httpStatus"]
                if (httpStatus != null) {
                    Text(
                        stringResource(R.string.diagnostics_http, httpStatus),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                saved.issue.context["googleReason"]?.let { googleReason ->
                    Text(googleReason, style = MaterialTheme.typography.bodySmall)
                }
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                stringResource(R.string.diagnostics_view_error_details),
            )
        }
    }
}

private fun formatDiagnosticTime(timestamp: Long): String = DateTimeFormatter
    .ofLocalizedDateTime(FormatStyle.MEDIUM)
    .withZone(ZoneId.systemDefault())
    .format(Instant.ofEpochMilli(timestamp))

@Preview
@Composable
private fun EmptyDiagnosticsPreview() {
    ShipWingTheme { DiagnosticsScreen(DiagnosticsUiState(isLoading = false)) {} }
}
