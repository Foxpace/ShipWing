package com.tomasrepcik.shipwing.feature.applications.presentation.details.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.model.StoreAppNotificationRules
import com.tomasrepcik.shipwing.core.model.StoreAppNotificationRuleMode
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.TrackType

@Composable
internal fun StoreAppNotificationSettings(
    notifications: StoreAppNotificationRules,
    onOverrideChange: (StoreAppNotificationRuleMode) -> Unit,
    onTrackChange: (TrackType, NotificationStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    ShipWingCard(
        modifier.fillMaxWidth().padding(
            horizontal = ShipWingSpacing.screen,
            vertical = ShipWingSpacing.compact,
        ),
    ) {
        Column {
            NotificationOverrideSwitch(
                isCustom = notifications.mode == StoreAppNotificationRuleMode.CUSTOM,
                onOverrideChange = onOverrideChange,
            )
            if (notifications.mode == StoreAppNotificationRuleMode.CUSTOM) {
                Column(Modifier.fillMaxWidth().padding(horizontal = ShipWingSpacing.screen)) {
                    NotificationRuleSwitch(
                        label = stringResource(R.string.track_internal_short),
                        checked = notifications.trackRules.internal.isEnabled,
                        onChanged = { enabled ->
                            onTrackChange(TrackType.INTERNAL, NotificationStatus.createFrom(enabled))
                        },
                    )
                    NotificationRuleSwitch(
                        label = stringResource(R.string.track_closed_short),
                        checked = notifications.trackRules.closed.isEnabled,
                        onChanged = { enabled ->
                            onTrackChange(TrackType.CLOSED, NotificationStatus.createFrom(enabled))
                        },
                    )
                    NotificationRuleSwitch(
                        label = stringResource(R.string.track_open_short),
                        checked = notifications.trackRules.open.isEnabled,
                        onChanged = { enabled ->
                            onTrackChange(TrackType.OPEN, NotificationStatus.createFrom(enabled))
                        },
                    )
                    NotificationRuleSwitch(
                        label = stringResource(R.string.track_production),
                        checked = notifications.trackRules.production.isEnabled,
                        onChanged = { enabled ->
                            onTrackChange(TrackType.PRODUCTION, NotificationStatus.createFrom(enabled))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationOverrideSwitch(
    isCustom: Boolean,
    onOverrideChange: (StoreAppNotificationRuleMode) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(ShipWingSpacing.screen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.details_notification_override),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                stringResource(R.string.details_notification_override_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = isCustom,
            onCheckedChange = { enabled ->
                val newOverride = if (enabled) {
                    StoreAppNotificationRuleMode.CUSTOM
                } else {
                    StoreAppNotificationRuleMode.INHERIT_GLOBAL
                }
                onOverrideChange(newOverride)
            },
            modifier = Modifier.padding(start = ShipWingSpacing.item),
        )
    }
}

@Composable
private fun NotificationRuleSwitch(
    label: String,
    checked: Boolean,
    onChanged: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onChanged)
    }
}
