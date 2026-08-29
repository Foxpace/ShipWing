package com.tomasrepcik.shipwing.feature.applications.presentation.applications.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationGroup
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationSort
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsAction
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsUiState
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.InstalledFilter
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.displayLabel

@Composable
internal fun ApplicationSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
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
        modifier = modifier.fillMaxWidth().padding(
            horizontal = ShipWingSpacing.screen,
            vertical = ShipWingSpacing.compact,
        ),
    )
}

@Composable
internal fun ApplicationFilters(
    state: ApplicationsUiState,
    onAction: (ApplicationsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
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
                    val nextFilter = when (state.installedFilter) {
                        InstalledFilter.ALL -> InstalledFilter.INSTALLED
                        InstalledFilter.INSTALLED -> InstalledFilter.NOT_INSTALLED
                        InstalledFilter.NOT_INSTALLED -> InstalledFilter.ALL
                    }
                    onAction(ApplicationsAction.InstalledFilterChanged(nextFilter))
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
        item { AccountFilter(state = state, onAction = onAction) }
        item { SortMenu(state = state, onAction = onAction) }
        item { GroupMenu(state = state, onAction = onAction) }
    }
}

@Composable
private fun AccountFilter(state: ApplicationsUiState, onAction: (ApplicationsAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selectedAccountLabel = state.availableAccounts
        .firstOrNull { (accountId) -> accountId == state.accountFilter }
        ?.second
        ?: stringResource(R.string.applications_all_accounts)

    Box {
        TextButton(onClick = { expanded = true }) {
            Text(selectedAccountLabel)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.applications_all_accounts)) },
                onClick = {
                    expanded = false
                    onAction(ApplicationsAction.AccountFilterChanged(null))
                },
            )
            state.availableAccounts.forEach { (accountId, accountLabel) ->
                DropdownMenuItem(
                    text = { Text(accountLabel) },
                    onClick = {
                        expanded = false
                        onAction(ApplicationsAction.AccountFilterChanged(accountId))
                    },
                )
            }
        }
    }
}

@Composable
private fun SortMenu(state: ApplicationsUiState, onAction: (ApplicationsAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Box {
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
}

@Composable
private fun GroupMenu(state: ApplicationsUiState, onAction: (ApplicationsAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Box {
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
}
