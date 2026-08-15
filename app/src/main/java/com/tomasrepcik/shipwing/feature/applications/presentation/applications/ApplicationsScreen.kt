@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.applications.presentation.applications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Card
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.core.designsystem.EmptyState
import com.tomasrepcik.shipwing.core.designsystem.LoadingState
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary

@Composable
fun ApplicationsScreen(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Apps") },
                actions = {
                    IconButton(onClick = { onAction(ApplicationsAction.RefreshClicked) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh applications")
                    }
                    IconButton(onClick = { onAction(ApplicationsAction.AddManualPackageClicked) }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Enter package name")
                    }
                    IconButton(onClick = { onAction(ApplicationsAction.AddAccountClicked) }) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = "Add account")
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
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { value -> onAction(ApplicationsAction.QueryChanged(value)) },
                    label = { Text("Search name or package") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
                FilterControls(state, onAction)
                when {
                    state.isLoading -> LoadingState()
                    state.visibleApplications.isEmpty() -> EmptyState(
                        title = "No applications",
                        message = state.userMessage ?: "Add an account or change the current filters.",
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
        ?: "Choose account"
    AlertDialog(
        onDismissRequest = { onAction(ApplicationsAction.ManualPackageCancelled) },
        title = { Text("Add package name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Use this when Google Play discovery is incomplete.")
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
                    label = { Text("Package name") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAction(ApplicationsAction.ManualPackageConfirmed) },
                enabled = state.manualAccountId != null && state.manualPackageName.isNotBlank(),
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = { onAction(ApplicationsAction.ManualPackageCancelled) }) { Text("Cancel") }
        },
    )
}

@Composable
private fun FilterControls(state: ApplicationsUiState, onAction: (ApplicationsAction) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = state.favoritesOnly,
                onClick = { onAction(ApplicationsAction.FavoritesOnlyChanged(!state.favoritesOnly)) },
                label = { Text("Favorites") },
                leadingIcon = { Icon(Icons.Default.Favorite, contentDescription = null) },
                modifier = Modifier.padding(start = 16.dp),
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
                label = { Text("New builds") },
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
    val label = state.availableAccounts.firstOrNull { (id) -> id == state.accountFilter }?.second ?: "All accounts"
    TextButton(onClick = { expanded = true }) { Text(label) }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        DropdownMenuItem(
            text = { Text("All accounts") },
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
    TextButton(onClick = { expanded = true }) { Text("Sort: ${state.sort.displayLabel()}") }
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
    TextButton(onClick = { expanded = true }) { Text("Group: ${state.group.displayLabel()}") }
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
@Suppress("CognitiveComplexMethod")
private fun ApplicationList(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.visibleApplications.groupBy(state::groupLabel).forEach { (group, applications) ->
            if (group != null) {
                item(key = "header:$group") {
                    Text(
                        group,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            items(applications, key = { app -> "${app.identity.accountId.value}:${app.identity.packageName}" }) { app ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clickable { onAction(ApplicationsAction.ApplicationClicked(app.identity)) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(app.name, style = MaterialTheme.typography.titleMedium)
                        Text(app.identity.packageName, style = MaterialTheme.typography.bodySmall)
                        Text(app.accountLabel, style = MaterialTheme.typography.labelMedium)
                        val installed = app.installedVersionCode ?: "—"
                        val latest = app.latestVersionCode ?: "—"
                        val versions = "Installed $installed • Latest $latest"
                        Text(versions, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onAction(ApplicationsAction.FavoriteClicked(app.identity)) }) {
                        Icon(
                            imageVector = if (app.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (app.isFavorite) "Remove favorite" else "Add favorite",
                        )
                    }
                }
            }
            }
        }
    }
}

private fun InstalledFilter.displayLabel(): String = when (this) {
    InstalledFilter.ALL -> "All installs"
    InstalledFilter.INSTALLED -> "Installed"
    InstalledFilter.NOT_INSTALLED -> "Not installed"
}

private fun ApplicationSort.displayLabel(): String = name.lowercase().replaceFirstChar(Char::titlecase)

private fun ApplicationGroup.displayLabel(): String = name.lowercase().replaceFirstChar(Char::titlecase)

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
