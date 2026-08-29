package com.tomasrepcik.shipwing.feature.settings.presentation.settings.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.model.TrackNotificationRules
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.TrackType

@Composable
internal fun PrivacyLockSetting(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
) {
    SettingsSectionTitle(stringResource(R.string.settings_privacy))
    SettingsCard {
        SettingSwitchRow(
            title = stringResource(R.string.settings_privacy_lock),
            checked = enabled,
            onCheckedChange = onEnabledChange,
        )
    }
}

@Composable
internal fun AppearanceSetting(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    SettingsSectionTitle(stringResource(R.string.settings_appearance))
    SettingsCard {
        ThemeModeSelector(
            selected = themeMode,
            onSelected = onThemeModeChange,
        )
    }
}

@Composable
internal fun CellularMetadataSetting(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
) {
    SettingsSectionTitle(stringResource(R.string.settings_data_usage))
    SettingsCard {
        SettingSwitchRow(
            title = stringResource(R.string.settings_cellular_metadata),
            description = stringResource(R.string.settings_cellular_metadata_description),
            checked = enabled,
            onCheckedChange = onEnabledChange,
        )
    }
}

@Composable
internal fun NotificationSettings(
    trackNotificationRules: TrackNotificationRules,
    onStatusChange: (TrackType, NotificationStatus) -> Unit,
) {
    SettingsSectionTitle(stringResource(R.string.settings_notifications))
    SettingsCard {
        TrackNotificationSetting(
            title = stringResource(R.string.track_internal),
            status = trackNotificationRules.internal,
            onStatusChange = { status -> onStatusChange(TrackType.INTERNAL, status) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        TrackNotificationSetting(
            title = stringResource(R.string.track_closed),
            status = trackNotificationRules.closed,
            onStatusChange = { status -> onStatusChange(TrackType.CLOSED, status) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        TrackNotificationSetting(
            title = stringResource(R.string.track_open),
            status = trackNotificationRules.open,
            onStatusChange = { status -> onStatusChange(TrackType.OPEN, status) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        TrackNotificationSetting(
            title = stringResource(R.string.track_production),
            status = trackNotificationRules.production,
            onStatusChange = { status -> onStatusChange(TrackType.PRODUCTION, status) },
        )
    }
}

@Composable
internal fun LocalDataSetting(onEraseAll: () -> Unit) {
    SettingsSectionTitle(stringResource(R.string.settings_local_data))
    OutlinedButton(
        onClick = onEraseAll,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShipWingSpacing.screen),
    ) {
        Text(stringResource(R.string.settings_erase_all))
    }
}
