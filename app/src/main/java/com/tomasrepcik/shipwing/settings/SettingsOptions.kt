package com.tomasrepcik.shipwing.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.design.ShipWingSpacing

@Composable
internal fun PrivacyLockSetting(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
) {
    SettingsSectionTitle(stringResource(R.string.settings_privacy))
    SettingSwitchRow(
        title = stringResource(R.string.settings_privacy_lock),
        icon = Icons.Outlined.Fingerprint,
        checked = enabled,
        onCheckedChange = onEnabledChange,
    )
}

@Composable
internal fun AppearanceSetting(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    SettingsSectionTitle(stringResource(R.string.settings_appearance))
    ThemeModeSelector(
        selected = themeMode,
        onSelected = onThemeModeChange,
    )
}

@Composable
internal fun CellularMetadataSetting(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
) {
    SettingsSectionTitle(stringResource(R.string.settings_data_usage))
    SettingSwitchRow(
        title = stringResource(R.string.settings_cellular_metadata),
        icon = Icons.Outlined.SignalCellularAlt,
        description = stringResource(R.string.settings_cellular_metadata_description),
        checked = enabled,
        onCheckedChange = onEnabledChange,
    )
}

@Composable
internal fun LocalDataSetting(onEraseAll: () -> Unit) {
    SettingsSectionTitle(stringResource(R.string.settings_local_data))
    OutlinedButton(
        shape = MaterialTheme.shapes.small,
        onClick = onEraseAll,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShipWingSpacing.screen),
    ) {
        Text(stringResource(R.string.settings_erase_all))
    }
}
