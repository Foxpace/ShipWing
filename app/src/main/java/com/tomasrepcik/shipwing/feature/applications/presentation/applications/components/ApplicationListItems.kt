package com.tomasrepcik.shipwing.feature.applications.presentation.applications.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsUiState
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.displayLabel

internal fun LazyListScope.createApplicationListItems(
    state: ApplicationsUiState,
    onOpenApplication: (StoreAppPackageId) -> Unit,
    onFavoriteToggle: (StoreAppPackageId) -> Unit,
) {
    val groupedApplications = state.visibleApplications.groupBy(state::calculateGroupKey)

    groupedApplications.forEach { (group, applications) ->
        if (group != null) {
            item(key = "header:$group") {
                Text(
                    group.displayLabel(),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(
                        horizontal = ShipWingSpacing.screen,
                        vertical = ShipWingSpacing.compact,
                    ),
                )
            }
        }
        items(
            items = applications,
            key = { storeAppPackage ->
                val storeAppPackageId = storeAppPackage.storeAppPackageId
                "${storeAppPackageId.accountId.value}:${storeAppPackageId.packageName}"
            },
        ) { storeAppPackage ->
            ApplicationCard(
                storeAppPackage = storeAppPackage,
                onOpen = { onOpenApplication(storeAppPackage.storeAppPackageId) },
                onFavoriteToggle = { onFavoriteToggle(storeAppPackage.storeAppPackageId) },
                modifier = Modifier.padding(horizontal = ShipWingSpacing.screen),
            )
        }
    }
}
