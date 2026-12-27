@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.storeapps.browse

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.platform.design.AppTile
import com.tomasrepcik.shipwing.platform.design.EmptyState
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.platform.design.LoadingState
import com.tomasrepcik.shipwing.platform.design.ShipWingSpacing
import com.tomasrepcik.shipwing.platform.design.ShipWingTheme
import com.tomasrepcik.shipwing.platform.design.ShipWingTopBar
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId

@Composable
fun ApplicationsScreen(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ApplicationsTopBar(state.applications.isNotEmpty(), onAction) },
    ) { padding ->
        ApplicationsContent(state, onAction, Modifier.padding(padding))
    }
}

@Composable
private fun ApplicationsTopBar(hasApps: Boolean, onAction: (ApplicationsAction) -> Unit) {
    ShipWingTopBar(
        title = stringResource(R.string.app_name),
        leading = {
            if (hasApps) {
                Image(
                    painterResource(R.drawable.shipwing_mark),
                    contentDescription = null,
                    modifier = Modifier.padding(horizontal = 8.dp).size(32.dp),
                )
            } else {
                Spacer(Modifier.size(8.dp))
            }
        },
        actions = {
            if (hasApps) IconButton(onClick = { onAction(ApplicationsAction.RefreshClicked) }) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.action_refresh_applications),
                )
            }
            IconButton(onClick = { onAction(ApplicationsAction.OpenSettings) }) {
                Icon(
                    Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.settings_title),
                )
            }
        },
    )
}

@Composable
private fun ApplicationsContent(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
    modifier: Modifier,
) {
    Column(modifier.fillMaxSize()) {
        if (state.applications.isNotEmpty()) ApplicationSearchField(
            query = state.query,
            onQueryChange = { searchQuery -> onAction(ApplicationsAction.QueryChanged(searchQuery)) },
        )
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onAction(ApplicationsAction.RefreshClicked) },
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            ApplicationList(state, onAction)
        }
    }
}

@Composable
private fun ApplicationList(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
) {
    val bottomPadding = if (!state.isLoading && state.visibleApplications.isNotEmpty()) {
        ShipWingSpacing.section
    } else {
        0.dp
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("applications-refresh-content"),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        applicationListContent(state, onAction)
    }
}

private fun LazyListScope.applicationListContent(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
) {
    when {
        state.isLoading -> item(key = "applications-loading") {
            LoadingState(Modifier.fillParentMaxSize())
        }
        state.error != null && state.applications.isEmpty() -> item(key = "applications-error") {
            ErrorScreen(
                error = state.error,
                title = stringResource(R.string.app_name),
                modifier = Modifier.fillParentMaxSize(),
                actionLabel = stringResource(R.string.action_retry),
                onActionClick = { onAction(ApplicationsAction.RetryClicked) },
            )
        }
        state.needsAccount -> item(key = "connect-account") {
            ConnectAccount(Modifier.fillParentMaxSize().testTag("applications-empty-state"), onAction)
        }
        state.visibleApplications.isEmpty() && state.query.isNotBlank() -> item(key = "no-results") {
            EmptyState(
                icon = Icons.Outlined.SearchOff,
                title = stringResource(R.string.search_no_results),
                message = stringResource(R.string.search_try_again),
                modifier = Modifier.fillParentMaxSize(),
            ) {
                Button(
                    shape = MaterialTheme.shapes.small,
                    onClick = { onAction(ApplicationsAction.QueryChanged("")) },
                ) {
                    Text(stringResource(R.string.search_clear))
                }
            }
        }
        state.visibleApplications.isEmpty() -> item(key = "applications-empty") {
            NoAccessibleApps(state, onAction, Modifier.fillMaxWidth().testTag("applications-empty-state"))
        }
        else -> createApplicationListItems(state, onAction)
    }
}

@Composable
private fun NoAccessibleApps(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        AppTile(Icons.Outlined.ManageAccounts)
        Text(stringResource(R.string.applications_empty_title), style = MaterialTheme.typography.titleLarge)
        state.accounts.singleOrNull()?.let { account ->
            Text(account.label, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
            account.lastRefreshedAt?.let { LastRefresh(it) }
        }
        Text(
            stringResource(R.string.applications_empty_message),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.applications_access_steps),
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(
            shape = MaterialTheme.shapes.small,
            onClick = { onAction(ApplicationsAction.RefreshClicked) },
            enabled = !state.isRefreshing,
        ) {
            Text(stringResource(R.string.action_refresh_applications))
        }
        TextButton(onClick = { onAction(ApplicationsAction.AddAccountClicked) }) {
            Text(stringResource(R.string.action_add_account))
        }
    }
}

@Composable
private fun ConnectAccount(modifier: Modifier, onAction: (ApplicationsAction) -> Unit) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Image(
            painterResource(R.drawable.shipwing_mark),
            contentDescription = null,
            modifier = Modifier.size(76.dp),
        )
        Text(
            text = stringResource(R.string.connect_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.connect_description),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(
            shape = MaterialTheme.shapes.small,
            onClick = { onAction(ApplicationsAction.AddAccountClicked) },
        ) {
            Text(stringResource(R.string.action_add_account))
        }
        TextButton(onClick = { onAction(ApplicationsAction.OpenIntroduction) }) {
            Text(stringResource(R.string.introduction_title))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ConnectAccountPreview() {
    ShipWingTheme { ApplicationsScreen(ApplicationsUiState(isLoading = false), {}) }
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
