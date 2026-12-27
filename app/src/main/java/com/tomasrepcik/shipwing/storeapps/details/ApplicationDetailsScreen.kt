package com.tomasrepcik.shipwing.storeapps.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.platform.design.LoadingState
import com.tomasrepcik.shipwing.platform.design.ShipWingSpacing
import com.tomasrepcik.shipwing.platform.design.ShipWingTopBar
import com.tomasrepcik.shipwing.platform.design.resolveLocalizedText
import com.tomasrepcik.shipwing.storeapps.icons.AppIcon
import com.tomasrepcik.shipwing.storeapps.manage.InstallationStatus

@Composable
fun ApplicationDetailsScreen(state: ApplicationDetailsUiState, onAction: (ApplicationDetailsAction) -> Unit) {
    val appName = state.history.app?.displayName ?: state.packageName

    Scaffold(
        topBar = {
            ShipWingTopBar(
                title = appName,
                titleStyle = MaterialTheme.typography.titleMedium,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = { onAction(ApplicationDetailsAction.BackClicked) },
            )
        },
    ) { padding ->
        ApplicationDetailsContent(
            state = state,
            appName = appName,
            onAction = onAction,
            modifier = Modifier.padding(padding),
        )
    }

    if (state.confirmUninstall) {
        UninstallAppConfirmation(appName, onAction)
    }
}

@Composable
private fun ApplicationDetailsContent(
    state: ApplicationDetailsUiState,
    appName: String,
    onAction: (ApplicationDetailsAction) -> Unit,
    modifier: Modifier,
) {
    when {
        state.isLoading -> LoadingState(modifier)
        state.error != null && state.history.builds.isEmpty() -> ErrorScreen(
            error = state.error,
            title = appName,
            modifier = modifier,
            actionLabel = stringResource(R.string.action_retry),
            onActionClick = { onAction(ApplicationDetailsAction.RetryClicked) },
        )
        else -> AppBuildList(state, onAction, modifier)
    }
}

@Composable
private fun UninstallAppConfirmation(
    appName: String,
    onAction: (ApplicationDetailsAction) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onAction(ApplicationDetailsAction.UninstallCancelled) },
        title = { Text(stringResource(R.string.app_uninstall)) },
        text = { Text(stringResource(R.string.app_uninstall_warning, appName)) },
        confirmButton = {
            TextButton(onClick = { onAction(ApplicationDetailsAction.UninstallConfirmed) }) {
                Text(stringResource(R.string.app_uninstall))
            }
        },
        dismissButton = {
            TextButton(onClick = { onAction(ApplicationDetailsAction.UninstallCancelled) }) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun LaneSelector(state: ApplicationDetailsUiState, onAction: (ApplicationDetailsAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { expanded = true },
            enabled = state.installation?.isBusy != true,
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.app_lane, state.history.track.orEmpty()),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                )
                Icon(Icons.Default.ExpandMore, contentDescription = null)
            }
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            state.history.tracks.forEach { track ->
                DropdownMenuItem(
                    text = { Text(track) },
                    onClick = {
                        expanded = false
                        onAction(ApplicationDetailsAction.TrackSelected(track))
                    },
                )
            }
        }
    }
}

@Composable
private fun AppBuildList(
    state: ApplicationDetailsUiState,
    onAction: (ApplicationDetailsAction) -> Unit,
    modifier: Modifier,
) {
    val list = rememberLazyListState()
    LaunchedEffect(state.foundBuild?.id) {
        if (state.foundBuild != null) list.scrollToItem(0)
    }
    LazyColumn(
        state = list,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
    ) {
        item { AppSummary(state, onAction) }
        if (state.error != null) item { DetailsError(state.error, onAction) }
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.app_builds), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = { onAction(ApplicationDetailsAction.OpenBuildSearch) }) {
                    Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.app_find_build), Modifier.padding(start = 6.dp))
                }
            }
        }
        showBuilds(state, onAction)
        state.history.reportingError?.let { error ->
            item {
                Text(stringResource(R.string.build_reports_unavailable))
                DetailsError(error, onAction)
            }
        }
        state.earlier?.let { earlier ->
            if (!earlier.range.isEmpty()) item { EarlierBuildControls(earlier, onAction) }
        }
    }
    if (state.showBuildSearch) BuildSearchDialog(state, onAction)
}

@Composable
private fun AppSummary(state: ApplicationDetailsUiState, onAction: (ApplicationDetailsAction) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.section)) {
        AppBuildHeader(state)
        if (state.installedVersionCode != null) {
            OutlinedButton(
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                onClick = { onAction(ApplicationDetailsAction.UninstallClicked) },
                enabled = state.installation?.isBusy != true,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.app_uninstall), Modifier.padding(start = 8.dp))
            }
        }
        if (state.history.tracks.isNotEmpty()) LaneSelector(state, onAction)
        state.installation?.let { InstallationStatus(it) }
    }
}

@Composable
private fun BuildSearchDialog(state: ApplicationDetailsUiState, onAction: (ApplicationDetailsAction) -> Unit) {
    AlertDialog(
        onDismissRequest = { onAction(ApplicationDetailsAction.CloseBuildSearch) },
        title = { Text(stringResource(R.string.app_find_build)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = state.versionLookup,
                    onValueChange = { onAction(ApplicationDetailsAction.VersionLookupChanged(it)) },
                    label = { Text(stringResource(R.string.app_find_build_number)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                state.lookupMessage?.let { Text(it.resolveLocalizedText()) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !state.isLookingUp,
                onClick = { onAction(ApplicationDetailsAction.LookupClicked) },
            ) {
                Text(stringResource(R.string.app_find_build))
            }
        },
        dismissButton = {
            TextButton(onClick = { onAction(ApplicationDetailsAction.CloseBuildSearch) }) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun AppBuildHeader(state: ApplicationDetailsUiState) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AppIcon(state.icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(state.packageName, style = MaterialTheme.typography.titleSmall)
            state.history.app?.let { app ->
                Text(
                    app.accountLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.installedVersionCode?.let { installed ->
                val name = state.history.installedVersionName
                val label = if (name.isNullOrBlank()) {
                    stringResource(R.string.app_installed_build, installed)
                } else {
                    stringResource(R.string.app_installed_build_version, installed, name)
                }
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun LazyListScope.showBuilds(
    state: ApplicationDetailsUiState,
    onAction: (ApplicationDetailsAction) -> Unit,
) {
    if (state.visibleBuilds.isEmpty()) item {
        Text(stringResource(R.string.details_empty_message))
    }
    items(
        items = state.visibleBuilds,
        key = { "${it.track}:${it.versionCode}" },
    ) { build ->
        BuildRow(build, state, onAction)
    }
}
