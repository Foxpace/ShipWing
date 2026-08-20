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
import com.tomasrepcik.shipwing.core.model.ApplicationSummary

@Composable
fun ApplicationCard(
    application: ApplicationSummary,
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
            AppTile(application.name)
            ApplicationIdentity(application, Modifier.weight(1f))
            FavoriteButton(application, onFavoriteToggle)
        }
    }
}

@Composable
private fun ApplicationIdentity(application: ApplicationSummary, modifier: Modifier = Modifier) {
    val (statusLabel, statusTone) = applicationStatus(application)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact / 2)) {
        Text(application.name, style = MaterialTheme.typography.titleMedium)
        Text(
            application.identity.packageName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact)) {
            StatusPill(application.accountLabel)
            StatusPill(statusLabel, statusTone)
        }
    }
}

@Composable
private fun FavoriteButton(application: ApplicationSummary, onFavoriteToggle: () -> Unit) {
    val icon: ImageVector = if (application.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder
    val description = stringResource(
        if (application.isFavorite) R.string.applications_remove_favorite else R.string.applications_add_favorite,
    )
    val tint = if (application.isFavorite) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    IconButton(onClick = onFavoriteToggle) {
        Icon(imageVector = icon, contentDescription = description, tint = tint)
    }
}

@Composable
private fun applicationStatus(application: ApplicationSummary): Pair<String, StatusTone> {
    val hasUpdate = application.latestVersionCode != null &&
        (application.installedVersionCode == null ||
            application.latestVersionCode > application.installedVersionCode)
    return if (hasUpdate) {
        stringResource(R.string.applications_update_version, application.latestVersionCode) to StatusTone.ACCENT
    } else {
        val label = stringResource(
            if (application.installedVersionCode == null) {
                R.string.applications_filter_not_installed
            } else {
                R.string.applications_up_to_date
            },
        )
        label to StatusTone.SUCCESS
    }
}
