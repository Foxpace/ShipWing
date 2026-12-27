package com.tomasrepcik.shipwing.storeapps.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.design.ShipWingSpacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal fun LazyListScope.createApplicationListItems(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
) {
    state.accountGroups.forEach { (accountId, label, apps, lastRefreshedAt) ->
        item(key = "account:${accountId.value}") {
            Column(
                Modifier.padding(horizontal = ShipWingSpacing.screen)
                    .padding(top = ShipWingSpacing.section, bottom = ShipWingSpacing.item),
                verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.detail),
            ) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                lastRefreshedAt?.let { LastRefresh(it) }
            }
        }
        itemsIndexed(
            items = apps,
            key = { _, app -> "app:${accountId.value}:${app.storeAppPackageId.packageName}" },
        ) { index, app ->
            val top = if (index == 0) 16.dp else 0.dp
            val bottom = if (index == apps.lastIndex) 16.dp else 0.dp
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = ShipWingSpacing.screen))
            ApplicationCard(
                state = state.cardFor(app),
                onAction = onAction,
                modifier = Modifier.padding(horizontal = ShipWingSpacing.screen)
                    .clip(RoundedCornerShape(top, top, bottom, bottom))
                    .testTag("app:${accountId.value}:${app.storeAppPackageId.packageName}"),
            )
        }
    }
}

@Composable
internal fun LastRefresh(time: Instant) {
    val formatted = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
        .format(time)
    Text(
        stringResource(R.string.last_refresh, formatted),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
