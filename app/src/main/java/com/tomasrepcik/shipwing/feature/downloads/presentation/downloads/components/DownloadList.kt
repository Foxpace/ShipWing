package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.model.ApkSetDownload

@Composable
internal fun DownloadList(
    downloads: List<ApkSetDownload>,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit,
    onInstall: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = ShipWingSpacing.screen,
            top = ShipWingSpacing.compact,
            end = ShipWingSpacing.screen,
            bottom = ShipWingSpacing.section,
        ),
        verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
    ) {
        items(downloads, key = ApkSetDownload::id) { download ->
            DownloadCard(
                download = download,
                onCancel = { onCancel(download.id) },
                onDelete = { onDelete(download.id) },
                onInstall = { onInstall(download.id) },
            )
        }
    }
}
