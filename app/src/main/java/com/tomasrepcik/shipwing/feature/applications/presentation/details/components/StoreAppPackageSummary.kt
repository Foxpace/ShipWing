package com.tomasrepcik.shipwing.feature.applications.presentation.details.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.AppTile
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.StatusPill
import com.tomasrepcik.shipwing.core.designsystem.StatusTone

@Composable
internal fun StoreAppPackageSummary(
    packageName: String,
    installedVersionCode: Long?,
    modifier: Modifier = Modifier,
) {
    ShipWingCard(
        modifier.fillMaxWidth().padding(
            horizontal = ShipWingSpacing.screen,
            vertical = ShipWingSpacing.compact,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(ShipWingSpacing.screen),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
        ) {
            AppTile(packageName.substringAfterLast('.'))
            Text(
                packageName,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            StatusPill(
                label = installedVersionCode?.let { versionCode ->
                    stringResource(R.string.details_installed_version, versionCode)
                } ?: stringResource(R.string.applications_filter_not_installed),
                tone = if (installedVersionCode == null) StatusTone.NEUTRAL else StatusTone.SUCCESS,
            )
        }
    }
}
