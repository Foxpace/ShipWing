@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.settings.presentation.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.NotificationStatus

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    showEraseConfirmation: Boolean,
    modifier: Modifier = Modifier,
) {
    val notificationRules = state.settings.notifications
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ShipWingTopBar("Settings", subtitle = "Privacy, appearance and updates") },
    ) { padding ->
        if (state.isLoading) {
            LoadingState(Modifier.padding(padding))
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            ) {
                SettingsSectionTitle("Privacy")
                SettingSwitch(
                    title = "Biometric privacy lock",
                    description = "Lock after 10 minutes in the background, with device credential fallback.",
                    checked = state.settings.privacyLockEnabled,
                    onCheckedChange = { enabled -> onAction(SettingsAction.PrivacyLockChanged(enabled)) },
                )
                SettingsSectionTitle("Appearance")
                ThemeModeSelector(
                    selected = state.settings.themeMode,
                    onSelected = { themeMode -> onAction(SettingsAction.ThemeModeChanged(themeMode)) },
                )
                SettingsSectionTitle("Data usage")
                SettingSwitch(
                    title = "Use mobile data for metadata",
                    description = "Allow app and release metadata to refresh on mobile data. APK downloads still " +
                        "require one-time confirmation.",
                    checked = state.settings.allowCellularMetadata,
                    onCheckedChange = { enabled -> onAction(SettingsAction.CellularMetadataChanged(enabled)) },
                )
                SettingsSectionTitle("Notifications")
                SettingSwitch(
                    title = "Internal testing",
                    description = "Notify for newly discovered internal-testing builds.",
                    checked = notificationRules.internal.isEnabled,
                    onCheckedChange = { enabled ->
                        onAction(
                            SettingsAction.TrackNotificationsChanged(
                                TrackType.INTERNAL,
                                NotificationStatus.from(enabled),
                            ),
                        )
                    },
                )
                SettingSwitch(
                    title = "Closed testing",
                    description = "Notify for newly discovered closed and custom-track builds.",
                    checked = notificationRules.closed.isEnabled,
                    onCheckedChange = { enabled ->
                        onAction(
                            SettingsAction.TrackNotificationsChanged(
                                TrackType.CLOSED,
                                NotificationStatus.from(enabled),
                            ),
                        )
                    },
                )
                SettingSwitch(
                    title = "Open testing",
                    description = "Notify for newly discovered open-testing builds.",
                    checked = notificationRules.open.isEnabled,
                    onCheckedChange = { enabled ->
                        onAction(
                            SettingsAction.TrackNotificationsChanged(
                                TrackType.OPEN,
                                NotificationStatus.from(enabled),
                            ),
                        )
                    },
                )
                SettingSwitch(
                    title = "Production",
                    description = "Notify for newly discovered production builds.",
                    checked = notificationRules.production.isEnabled,
                    onCheckedChange = { enabled ->
                        onAction(
                            SettingsAction.TrackNotificationsChanged(
                                TrackType.PRODUCTION,
                                NotificationStatus.from(enabled),
                            ),
                        )
                    },
                )
                SettingsSectionTitle("Local data")
                Button(
                    onClick = { onAction(SettingsAction.EraseAllClicked) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
                ) {
                    Text("Erase all ShipWing data")
                }
            }
        }
    }
    if (showEraseConfirmation) {
        AlertDialog(
            onDismissRequest = { onAction(SettingsAction.EraseAllCancelled) },
            title = { Text("Erase all local data?") },
            text = { Text("Accounts, credentials, metadata, encrypted APKs, settings, and history will be deleted.") },
            confirmButton = {
                TextButton(onClick = { onAction(SettingsAction.EraseAllConfirmed) }) { Text("Erase") }
            },
            dismissButton = {
                TextButton(onClick = { onAction(SettingsAction.EraseAllCancelled) }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ThemeModeSelector(
    selected: ThemeMode,
    onSelected: (ThemeMode) -> Unit,
) {
    ShipWingCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("App theme", style = MaterialTheme.typography.titleSmall)
            Text(
                "Follow the device theme or always use light or dark appearance.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            ) {
                ThemeMode.entries.forEachIndexed { index, themeMode ->
                    SegmentedButton(
                        selected = themeMode == selected,
                        onClick = { onSelected(themeMode) },
                        shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                        label = { Text(themeMode.displayName()) },
                    )
                }
            }
        }
    }
}

private fun ThemeMode.displayName(): String = when (this) {
    ThemeMode.SYSTEM -> "System"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 6.dp),
    )
}

@Composable
private fun SettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ShipWingCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() {
    ShipWingTheme { SettingsScreen(SettingsUiState(isLoading = false), {}, false) }
}
