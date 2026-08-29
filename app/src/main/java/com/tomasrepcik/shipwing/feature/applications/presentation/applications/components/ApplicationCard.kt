package com.tomasrepcik.shipwing.feature.applications.presentation.applications.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.AppTile
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.StatusPill
import com.tomasrepcik.shipwing.core.designsystem.StatusTone
import com.tomasrepcik.shipwing.core.model.StoreAppPackage

@Composable
fun ApplicationCard(
    storeAppPackage: StoreAppPackage,
    onOpen: () -> Unit,
    onFavoriteToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ShipWingCard(modifier = modifier.fillMaxWidth(), onClick = onOpen) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(ShipWingSpacing.screen),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
        ) {
            AppTile(storeAppPackage.displayName)
            ApplicationIdentity(storeAppPackage, Modifier.weight(1f))
            FavoriteButton(storeAppPackage, onFavoriteToggle)
        }
    }
}

@Composable
private fun ApplicationIdentity(storeAppPackage: StoreAppPackage, modifier: Modifier = Modifier) {
    val (statusLabel, statusTone) = determineApplicationStatus(storeAppPackage)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact / 2)) {
        Text(storeAppPackage.displayName, style = MaterialTheme.typography.titleMedium)
        Text(
            storeAppPackage.storeAppPackageId.packageName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact)) {
            StatusPill(storeAppPackage.accountLabel)
            StatusPill(statusLabel, statusTone)
        }
    }
}

@Composable
private fun FavoriteButton(storeAppPackage: StoreAppPackage, onFavoriteToggle: () -> Unit) {
    val icon: ImageVector = if (storeAppPackage.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder
    val description = stringResource(
        if (storeAppPackage.isFavorite) R.string.applications_remove_favorite else R.string.applications_add_favorite,
    )
    val tint = if (storeAppPackage.isFavorite) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    IconButton(onClick = onFavoriteToggle) {
        Icon(imageVector = icon, contentDescription = description, tint = tint)
    }
}

@Composable
private fun determineApplicationStatus(storeAppPackage: StoreAppPackage): Pair<String, StatusTone> {
    val hasUpdate = storeAppPackage.latestVersionCode != null &&
        (storeAppPackage.installedVersionCode == null ||
            storeAppPackage.latestVersionCode > storeAppPackage.installedVersionCode)
    return if (hasUpdate) {
        stringResource(R.string.applications_update_version, storeAppPackage.latestVersionCode) to StatusTone.ACCENT
    } else {
        val label = stringResource(
            if (storeAppPackage.installedVersionCode == null) {
                R.string.applications_filter_not_installed
            } else {
                R.string.applications_up_to_date
            },
        )
        label to StatusTone.SUCCESS
    }
}
