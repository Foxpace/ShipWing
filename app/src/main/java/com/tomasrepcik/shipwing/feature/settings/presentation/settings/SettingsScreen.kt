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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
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
        topBar = {
            ShipWingTopBar(stringResource(R.string.settings_title))
        },
    ) { padding ->
        if (state.isLoading) {
            LoadingState(Modifier.padding(padding))
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                    .padding(bottom = ShipWingSpacing.section),
            ) {
                SettingsSectionTitle(stringResource(R.string.settings_privacy))
                SettingsCard {
                    SettingSwitchRow(
                        title = stringResource(R.string.settings_privacy_lock),
                        description = stringResource(R.string.settings_privacy_lock_description),
                        checked = state.settings.privacyLockEnabled,
                        onCheckedChange = { enabled -> onAction(SettingsAction.PrivacyLockChanged(enabled)) },
                    )
                }
                SettingsSectionTitle(stringResource(R.string.settings_appearance))
                SettingsCard {
                    ThemeModeSelector(
                        selected = state.settings.themeMode,
                        onSelected = { themeMode -> onAction(SettingsAction.ThemeModeChanged(themeMode)) },
                    )
                }
                SettingsSectionTitle(stringResource(R.string.settings_data_usage))
                SettingsCard {
                    SettingSwitchRow(
                        title = stringResource(R.string.settings_cellular_metadata),
                        description = stringResource(R.string.settings_cellular_metadata_description),
                        checked = state.settings.allowCellularMetadata,
                        onCheckedChange = { enabled -> onAction(SettingsAction.CellularMetadataChanged(enabled)) },
                    )
                }
                SettingsSectionTitle(stringResource(R.string.settings_notifications))
                SettingsCard {
                    NotificationSwitch(
                        title = stringResource(R.string.track_internal),
                        checked = notificationRules.internal.isEnabled,
                        track = TrackType.INTERNAL,
                        onAction = onAction,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotificationSwitch(
                        title = stringResource(R.string.track_closed),
                        checked = notificationRules.closed.isEnabled,
                        track = TrackType.CLOSED,
                        onAction = onAction,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotificationSwitch(
                        title = stringResource(R.string.track_open),
                        checked = notificationRules.open.isEnabled,
                        track = TrackType.OPEN,
                        onAction = onAction,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotificationSwitch(
                        title = stringResource(R.string.track_production),
                        checked = notificationRules.production.isEnabled,
                        track = TrackType.PRODUCTION,
                        onAction = onAction,
                    )
                }
                SettingsSectionTitle(stringResource(R.string.settings_local_data))
                OutlinedButton(
                    onClick = { onAction(SettingsAction.EraseAllClicked) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ShipWingSpacing.screen),
                ) {
                    Text(stringResource(R.string.settings_erase_all))
                }
            }
        }
    }
    if (showEraseConfirmation) {
        AlertDialog(
            onDismissRequest = { onAction(SettingsAction.EraseAllCancelled) },
            title = { Text(stringResource(R.string.settings_erase_title)) },
            text = { Text(stringResource(R.string.settings_erase_message)) },
            confirmButton = {
                TextButton(onClick = { onAction(SettingsAction.EraseAllConfirmed) }) {
                    Text(stringResource(R.string.action_erase))
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(SettingsAction.EraseAllCancelled) }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun ThemeModeSelector(
    selected: ThemeMode,
    onSelected: (ThemeMode) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth().padding(ShipWingSpacing.screen),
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

@Composable
private fun ThemeMode.displayName(): String = when (this) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    ThemeMode.DARK -> stringResource(R.string.theme_dark)
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(
            start = ShipWingSpacing.screen,
            top = ShipWingSpacing.section,
            end = ShipWingSpacing.screen,
            bottom = ShipWingSpacing.compact,
        ),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    ShipWingCard(Modifier.fillMaxWidth().padding(horizontal = ShipWingSpacing.screen)) {
        Column(content = { content() })
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(ShipWingSpacing.screen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            description?.let { value ->
                Text(
                    value,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.padding(start = ShipWingSpacing.item),
        )
    }
}

@Composable
private fun NotificationSwitch(
    title: String,
    checked: Boolean,
    track: TrackType,
    onAction: (SettingsAction) -> Unit,
) {
    SettingSwitchRow(title = title, checked = checked) { enabled ->
        onAction(SettingsAction.TrackNotificationsChanged(track, NotificationStatus.from(enabled)))
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() {
    ShipWingTheme { SettingsScreen(SettingsUiState(isLoading = false), {}, false) }
}
