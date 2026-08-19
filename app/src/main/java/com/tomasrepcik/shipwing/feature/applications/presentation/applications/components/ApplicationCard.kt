package com.tomasrepcik.shipwing.feature.applications.presentation.applications.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.core.model.ApplicationSummary

@Composable
fun ApplicationCard(
    application: ApplicationSummary,
    onOpen: () -> Unit,
    onFavoriteToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(application.name, style = MaterialTheme.typography.titleMedium)
                Text(application.identity.packageName, style = MaterialTheme.typography.bodySmall)
                Text(application.accountLabel, style = MaterialTheme.typography.labelMedium)
                val installedVersion = application.installedVersionCode ?: "—"
                val latestVersion = application.latestVersionCode ?: "—"
                Text("Installed $installedVersion • Latest $latestVersion", style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onFavoriteToggle) {
                Icon(
                    imageVector = if (application.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (application.isFavorite) "Remove favorite" else "Add favorite",
                )
            }
        }
    }
}
