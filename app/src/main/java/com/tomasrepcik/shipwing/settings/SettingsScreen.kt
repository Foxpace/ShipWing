package com.tomasrepcik.shipwing.settings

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Info
import com.tomasrepcik.shipwing.platform.design.NavigationSetting
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.platform.design.LoadingState
import com.tomasrepcik.shipwing.platform.design.ShipWingTheme
import com.tomasrepcik.shipwing.platform.design.ShipWingSpacing
import com.tomasrepcik.shipwing.platform.design.ShipWingTopBar

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShipWingTopBar(
                title = stringResource(R.string.settings_title),
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = { onAction(SettingsAction.BackClicked) },
            )
        },
    ) { padding ->
        SettingsScreenContent(state, onAction, Modifier.padding(padding))
    }
    if (state.eraseState == EraseState.AWAITING_CONFIRMATION) {
        EraseAllDataConfirmation(
            onConfirm = { onAction(SettingsAction.EraseAllConfirmed) },
            onDismiss = { onAction(SettingsAction.EraseAllCancelled) },
        )
    }
}

@Composable
private fun SettingsScreenContent(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier,
) {
    when {
        state.isLoading -> LoadingState(modifier)
        state.error != null -> ErrorScreen(
            error = state.error,
            title = stringResource(R.string.settings_title),
            modifier = modifier,
            actionLabel = stringResource(R.string.action_retry),
            onActionClick = { onAction(SettingsAction.RetryClicked) },
        )
        else -> SettingsContent(state, onAction, modifier)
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
        SettingsSectionTitle(stringResource(R.string.accounts_title))
        NavigationSetting(stringResource(R.string.settings_manage_accounts), Icons.Outlined.ManageAccounts) {
            onAction(SettingsAction.OpenAccounts)
        }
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
        SettingsSectionTitle(stringResource(R.string.introduction_help))
        NavigationSetting(stringResource(R.string.introduction_title), Icons.Outlined.Info) {
            onAction(SettingsAction.OpenIntroduction)
        }
        NavigationSetting(stringResource(R.string.settings_privacy_policy), Icons.Outlined.Info) {
            onAction(SettingsAction.OpenPrivacyPolicy)
        }
        SettingsSectionTitle(stringResource(R.string.settings_diagnostics))
        NavigationSetting(stringResource(R.string.diagnostics_title), Icons.Outlined.BugReport) {
            onAction(SettingsAction.OpenDiagnostics)
        }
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
    ShipWingTheme { SettingsScreen(SettingsUiState(isLoading = false), {}) }
}
