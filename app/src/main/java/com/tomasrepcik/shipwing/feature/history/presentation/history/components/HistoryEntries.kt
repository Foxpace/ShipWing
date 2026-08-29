package com.tomasrepcik.shipwing.feature.history.presentation.history.components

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.StatusPill
import com.tomasrepcik.shipwing.core.designsystem.StatusTone
import com.tomasrepcik.shipwing.core.model.InstallationAction
import com.tomasrepcik.shipwing.core.model.InstallationResult
import com.tomasrepcik.shipwing.core.model.InstallationAttempt
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
internal fun HistoryEntries(
    entries: List<InstallationAttempt>,
    modifier: Modifier = Modifier,
) {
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
        items(entries, key = InstallationAttempt::id) { entry ->
            InstallationAttemptCard(entry)
        }
    }
}

@Composable
private fun InstallationAttemptCard(entry: InstallationAttempt) {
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
                    entry.storeAppName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(
                    entry.result.displayLabel(),
                    if (entry.result == InstallationResult.COMPLETED) {
                        StatusTone.SUCCESS
                    } else {
                        StatusTone.ERROR
                    },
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
                createHistoryTimeFormat().format(entry.occurredAt.atZone(ZoneId.systemDefault())),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            entry.error?.diagnosticMessage?.let { diagnostic ->
                Text(
                    diagnostic,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun InstallationResult.displayLabel(): String = stringResource(
    when (this) {
        InstallationResult.COMPLETED -> R.string.install_result_completed
        InstallationResult.CANCELLED -> R.string.install_result_cancelled
        InstallationResult.FAILED -> R.string.install_result_failed
    },
)

@Composable
private fun InstallationAction.displayLabel(): String = stringResource(
    when (this) {
        InstallationAction.INSTALL -> R.string.install_action_install
        InstallationAction.UPDATE -> R.string.install_action_update
        InstallationAction.REINSTALL -> R.string.install_action_reinstall
        InstallationAction.DOWNGRADE -> R.string.install_action_downgrade
    },
)

private fun createHistoryTimeFormat(): DateTimeFormatter = DateTimeFormatter
    .ofLocalizedDateTime(FormatStyle.MEDIUM)
    .withLocale(Locale.getDefault())
