package com.tomasrepcik.shipwing.feature.settings.presentation.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.ErrorScreen
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.components.AppearanceSetting
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.components.CellularMetadataSetting
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.components.LocalDataSetting
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.components.NotificationSettings
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.components.PrivacyLockSetting

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    showEraseConfirmation: Boolean,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShipWingTopBar(stringResource(R.string.settings_title))
        },
    ) { padding ->
        when {
            state.isLoading -> LoadingState(Modifier.padding(padding))
            state.error != null -> ErrorScreen(
                error = state.error,
                title = stringResource(R.string.settings_title),
                modifier = Modifier.padding(padding),
                actionLabel = stringResource(R.string.action_retry),
                onActionClick = { onAction(SettingsAction.RetryClicked) },
            )
            else -> SettingsContent(state, onAction, Modifier.padding(padding))
        }
    }
    if (showEraseConfirmation) {
        EraseAllDataConfirmation(
            onConfirm = { onAction(SettingsAction.EraseAllConfirmed) },
            onDismiss = { onAction(SettingsAction.EraseAllCancelled) },
        )
    }
}

@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(bottom = ShipWingSpacing.section),
    ) {
        PrivacyLockSetting(
            enabled = state.settings.privacyLockEnabled,
            onEnabledChange = { enabled ->
                onAction(SettingsAction.PrivacyLockChangeRequested(enabled))
            },
        )
        AppearanceSetting(
            themeMode = state.settings.themeMode,
            onThemeModeChange = { themeMode -> onAction(SettingsAction.ThemeModeChanged(themeMode)) },
        )
        CellularMetadataSetting(
            enabled = state.settings.allowCellularMetadata,
            onEnabledChange = { enabled -> onAction(SettingsAction.CellularMetadataChanged(enabled)) },
        )
        NotificationSettings(
            trackNotificationRules = state.settings.trackNotificationRules,
            onStatusChange = { trackType, status ->
                onAction(SettingsAction.TrackNotificationsChanged(trackType, status))
            },
        )
        LocalDataSetting(onEraseAll = { onAction(SettingsAction.EraseAllClicked) })
    }
}

@Composable
private fun EraseAllDataConfirmation(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_erase_title)) },
        text = { Text(stringResource(R.string.settings_erase_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.action_erase))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun SettingsPreview() {
    ShipWingTheme { SettingsScreen(SettingsUiState(isLoading = false), {}, false) }
}
