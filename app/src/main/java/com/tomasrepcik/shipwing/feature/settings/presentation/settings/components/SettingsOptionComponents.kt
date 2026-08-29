@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.settings.presentation.settings.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.ThemeMode

@Composable
internal fun ThemeModeSelector(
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
internal fun SettingsSectionTitle(title: String) {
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
internal fun SettingsCard(content: @Composable () -> Unit) {
    ShipWingCard(Modifier.fillMaxWidth().padding(horizontal = ShipWingSpacing.screen)) {
        Column(content = { content() })
    }
}

@Composable
internal fun SettingSwitchRow(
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
            description?.let { visibleDescription ->
                Text(
                    visibleDescription,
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
internal fun TrackNotificationSetting(
    title: String,
    status: NotificationStatus,
    onStatusChange: (NotificationStatus) -> Unit,
) {
    SettingSwitchRow(title = title, checked = status.isEnabled) { enabled ->
        onStatusChange(NotificationStatus.createFrom(enabled))
    }
}
