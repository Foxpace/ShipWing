package com.tomasrepcik.shipwing.storeapps.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.design.ShipWingSpacing
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.icons.AppIcon
import com.tomasrepcik.shipwing.storeapps.manage.BuildAction
import com.tomasrepcik.shipwing.storeapps.manage.InstallationStatus

@Composable
internal fun ApplicationCard(
    state: ApplicationCardState,
    onAction: (ApplicationsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val app = state.app
    val build = app.latestBuild
    Surface(
        modifier = modifier.fillMaxWidth(),
        onClick = { onAction(ApplicationsAction.ApplicationClicked(app.storeAppPackageId)) },
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = ShipWingSpacing.rowPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (build == null || state.installButton == null) {
                ApplicationHeader(state)
            } else {
                BuildAction(
                    button = state.installButton,
                    onInstall = { onAction(ApplicationsAction.InstallClicked(build)) },
                ) {
                    ApplicationHeader(state)
                }
            }
            state.installation?.let { InstallationStatus(it) }
        }
    }
}

@Composable
private fun ApplicationHeader(state: ApplicationCardState) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppIcon(state.icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(state.app.displayName, style = MaterialTheme.typography.titleMedium)
            if (state.showPackageName) {
                Text(
                    state.app.storeAppPackageId.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                releaseLabel(state.app.latestBuild),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun releaseLabel(build: StoreAppBuild?): String = when {
    build == null -> stringResource(R.string.details_empty_title)
    build.releaseName.isBlank() || build.releaseName == build.versionCode.toString() ->
        stringResource(R.string.build_number_label, build.versionCode)
    else -> stringResource(R.string.release_and_build, build.releaseName, build.versionCode)
}
