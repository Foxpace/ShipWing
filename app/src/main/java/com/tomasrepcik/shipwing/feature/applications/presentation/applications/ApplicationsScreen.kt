@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.applications.presentation.applications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.ErrorScreen
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppPackage
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.components.ApplicationFilters
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.components.ApplicationSearchField
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.components.ManualPackageDialog
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.components.createApplicationListItems

@Composable
fun ApplicationsScreen(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listBottomPadding = if (
        !state.isLoading && state.error == null && state.visibleApplications.isNotEmpty()
    ) {
        ShipWingSpacing.section
    } else {
        0.dp
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShipWingTopBar(
                title = stringResource(R.string.app_name),
                actions = {
                    IconButton(onClick = { onAction(ApplicationsAction.RefreshClicked) }) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.action_refresh_applications),
                        )
                    }
                    IconButton(onClick = { onAction(ApplicationsAction.AddManualPackageClicked) }) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.action_enter_package_name),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ApplicationSearchField(
                query = state.query,
                onQueryChange = { searchQuery ->
                    onAction(ApplicationsAction.QueryChanged(searchQuery))
                },
            )
            ApplicationFilters(state = state, onAction = onAction)
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { onAction(ApplicationsAction.RefreshClicked) },
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("applications-refresh-content"),
                    contentPadding = PaddingValues(bottom = listBottomPadding),
                    verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
                ) {
                    when {
                        state.isLoading -> item(key = "applications-loading") {
                            LoadingState(Modifier.fillParentMaxSize())
                        }
                        state.error != null -> item(key = "applications-error") {
                            ErrorScreen(
                                error = state.error,
                                title = stringResource(R.string.app_name),
                                modifier = Modifier.fillParentMaxSize(),
                                actionLabel = stringResource(R.string.action_retry),
                                onActionClick = { onAction(ApplicationsAction.RetryClicked) },
                            )
                        }
                        state.visibleApplications.isEmpty() -> item(key = "applications-empty") {
                            EmptyState(
                                title = stringResource(R.string.applications_empty_title),
                                message = stringResource(R.string.applications_empty_message),
                                modifier = Modifier.fillParentMaxSize().testTag("applications-empty-state"),
                            )
                        }
                        else -> createApplicationListItems(
                            state = state,
                            onOpenApplication = { storeAppPackageId ->
                                onAction(ApplicationsAction.ApplicationClicked(storeAppPackageId))
                            },
                            onFavoriteToggle = { storeAppPackageId ->
                                onAction(ApplicationsAction.FavoriteClicked(storeAppPackageId))
                            },
                        )
                    }
                }
            }
        }
    }

    if (state.showManualPackageDialog) {
        ManualPackageDialog(state = state, onAction = onAction)
    }
}

@Preview(showBackground = true)
@Composable
private fun ApplicationsContentPreview() {
    ShipWingTheme {
        ApplicationsScreen(
            state = ApplicationsUiState(
                isLoading = false,
                applications = listOf(
                    StoreAppPackage(
                        storeAppPackageId = StoreAppPackageId(AccountId("account"), "com.example.app"),
                        displayName = "Example App",
                        accountLabel = "QA account",
                        isFavorite = true,
                        installedVersionCode = 41,
                        latestVersionCode = 42,
                        lastUpdatedAt = null,
                    ),
                ),
            ),
            onAction = {},
        )
    }
}
