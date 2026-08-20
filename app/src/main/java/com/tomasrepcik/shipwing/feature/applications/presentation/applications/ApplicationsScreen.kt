@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.applications.presentation.applications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.core.designsystem.localized
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.components.ApplicationCard

@Composable
fun ApplicationsScreen(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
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
                    IconButton(onClick = { onAction(ApplicationsAction.AddAccountClicked) }) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = stringResource(R.string.action_add_account))
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onAction(ApplicationsAction.RefreshClicked) },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            Column(Modifier.fillMaxSize()) {
                TextField(
                    value = state.query,
                    onValueChange = { value -> onAction(ApplicationsAction.QueryChanged(value)) },
                    placeholder = { Text(stringResource(R.string.applications_search_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(
                        horizontal = ShipWingSpacing.screen,
                        vertical = ShipWingSpacing.compact,
                    ),
                )
                FilterControls(state, onAction)
                when {
                    state.isLoading -> LoadingState()
                    state.visibleApplications.isEmpty() -> EmptyState(
                        title = stringResource(R.string.applications_empty_title),
                        message = state.userMessage?.localized()
                            ?: stringResource(R.string.applications_empty_message),
                    )
                    else -> ApplicationList(state, onAction)
                }
            }
        }
    }
    if (state.showManualPackageDialog) ManualPackageDialog(state, onAction)
}

@Composable
private fun ManualPackageDialog(state: ApplicationsUiState, onAction: (ApplicationsAction) -> Unit) {
    var accountsExpanded by remember { mutableStateOf(false) }
    val selectedLabel = state.availableAccounts.firstOrNull { (id) -> id == state.manualAccountId }?.second
        ?: stringResource(R.string.applications_choose_account)
    AlertDialog(
        onDismissRequest = { onAction(ApplicationsAction.ManualPackageCancelled) },
        title = { Text(stringResource(R.string.applications_add_package_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact)) {
                Text(stringResource(R.string.applications_add_package_message))
                TextButton(onClick = { accountsExpanded = true }) { Text(selectedLabel) }
                DropdownMenu(expanded = accountsExpanded, onDismissRequest = { accountsExpanded = false }) {
                    state.availableAccounts.forEach { (id, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                accountsExpanded = false
                                onAction(ApplicationsAction.ManualAccountChanged(id))
                            },
                        )
                    }
                }
                OutlinedTextField(
                    value = state.manualPackageName,
                    onValueChange = { value -> onAction(ApplicationsAction.ManualPackageChanged(value)) },
                    label = { Text(stringResource(R.string.applications_package_name)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAction(ApplicationsAction.ManualPackageConfirmed) },
                enabled = state.manualAccountId != null && state.manualPackageName.isNotBlank(),
            ) { Text(stringResource(R.string.action_add)) }
        },
        dismissButton = {
            TextButton(onClick = { onAction(ApplicationsAction.ManualPackageCancelled) }) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun FilterControls(state: ApplicationsUiState, onAction: (ApplicationsAction) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = ShipWingSpacing.screen),
        horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact),
    ) {
        item {
            FilterChip(
                selected = state.favoritesOnly,
                onClick = { onAction(ApplicationsAction.FavoritesOnlyChanged(!state.favoritesOnly)) },
                label = { Text(stringResource(R.string.applications_favorites)) },
                leadingIcon = { Icon(Icons.Default.Favorite, contentDescription = null) },
            )
        }
        item {
            FilterChip(
                selected = state.installedFilter != InstalledFilter.ALL,
                onClick = {
                    val next = when (state.installedFilter) {
                        InstalledFilter.ALL -> InstalledFilter.INSTALLED
                        InstalledFilter.INSTALLED -> InstalledFilter.NOT_INSTALLED
                        InstalledFilter.NOT_INSTALLED -> InstalledFilter.ALL
                    }
                    onAction(ApplicationsAction.InstalledFilterChanged(next))
                },
                label = { Text(state.installedFilter.displayLabel()) },
            )
        }
        item {
            FilterChip(
                selected = state.newBuildsOnly,
                onClick = { onAction(ApplicationsAction.NewBuildsOnlyChanged(!state.newBuildsOnly)) },
                label = { Text(stringResource(R.string.applications_new_builds)) },
            )
        }
        item { AccountFilter(state, onAction) }
        item { SortMenu(state, onAction) }
        item { GroupMenu(state, onAction) }
    }
}

@Composable
private fun AccountFilter(state: ApplicationsUiState, onAction: (ApplicationsAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val label = state.availableAccounts.firstOrNull { (id) -> id == state.accountFilter }?.second
        ?: stringResource(R.string.applications_all_accounts)
    TextButton(onClick = { expanded = true }) { Text(label) }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.applications_all_accounts)) },
            onClick = {
                expanded = false
                onAction(ApplicationsAction.AccountFilterChanged(null))
            },
        )
        state.availableAccounts.forEach { (id, accountLabel) ->
            DropdownMenuItem(
                text = { Text(accountLabel) },
                onClick = {
                    expanded = false
                    onAction(ApplicationsAction.AccountFilterChanged(id))
                },
            )
        }
    }
}

@Composable
private fun SortMenu(state: ApplicationsUiState, onAction: (ApplicationsAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    TextButton(onClick = { expanded = true }) {
        Text(stringResource(R.string.applications_sort, state.sort.displayLabel()))
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        ApplicationSort.entries.forEach { sort ->
            DropdownMenuItem(
                text = { Text(sort.displayLabel()) },
                onClick = {
                    expanded = false
                    onAction(ApplicationsAction.SortChanged(sort))
                },
            )
        }
    }
}

@Composable
private fun GroupMenu(state: ApplicationsUiState, onAction: (ApplicationsAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    TextButton(onClick = { expanded = true }) {
        Text(stringResource(R.string.applications_group, state.group.displayLabel()))
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        ApplicationGroup.entries.forEach { group ->
            DropdownMenuItem(
                text = { Text(group.displayLabel()) },
                onClick = {
                    expanded = false
                    onAction(ApplicationsAction.GroupChanged(group))
                },
            )
        }
    }
}

@Composable
private fun ApplicationList(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
) {
    val groupedApplications = state.visibleApplications.groupBy(state::groupKey)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ShipWingSpacing.screen,
            top = ShipWingSpacing.item,
            end = ShipWingSpacing.screen,
            bottom = ShipWingSpacing.section,
        ),
        verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
    ) {
        groupedApplications.forEach { (group, applications) ->
            if (group != null) {
                item(key = "header:$group") {
                    Text(
                        group.displayLabel(),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(vertical = ShipWingSpacing.compact),
                    )
                }
            }
            items(applications, key = { app -> "${app.identity.accountId.value}:${app.identity.packageName}" }) { app ->
                ApplicationCard(
                    application = app,
                    onOpen = { onAction(ApplicationsAction.ApplicationClicked(app.identity)) },
                    onFavoriteToggle = { onAction(ApplicationsAction.FavoriteClicked(app.identity)) },
                    modifier = Modifier,
                )
            }
        }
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
                    ApplicationSummary(
                        identity = AppIdentity(AccountId("account"), "com.example.app"),
                        name = "Example App",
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
