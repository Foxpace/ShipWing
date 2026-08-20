package com.tomasrepcik.shipwing.feature.applications.presentation.applications

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R

@Composable
internal fun InstalledFilter.displayLabel(): String = when (this) {
    InstalledFilter.ALL -> stringResource(R.string.applications_filter_all_installs)
    InstalledFilter.INSTALLED -> stringResource(R.string.applications_filter_installed)
    InstalledFilter.NOT_INSTALLED -> stringResource(R.string.applications_filter_not_installed)
}

@Composable
internal fun ApplicationSort.displayLabel(): String = stringResource(
    when (this) {
        ApplicationSort.NAME -> R.string.applications_sort_name
        ApplicationSort.PACKAGE -> R.string.applications_sort_package
        ApplicationSort.ACCOUNT -> R.string.applications_sort_account
        ApplicationSort.INSTALLED -> R.string.applications_sort_installed
        ApplicationSort.UPDATE -> R.string.applications_sort_update
        ApplicationSort.RECENT -> R.string.applications_sort_recent
    },
)

@Composable
internal fun ApplicationGroup.displayLabel(): String = stringResource(
    when (this) {
        ApplicationGroup.NONE -> R.string.applications_group_none
        ApplicationGroup.NAME -> R.string.applications_group_name
        ApplicationGroup.PACKAGE -> R.string.applications_group_package
        ApplicationGroup.ACCOUNT -> R.string.applications_group_account
        ApplicationGroup.INSTALLED -> R.string.applications_group_installed
        ApplicationGroup.UPDATE -> R.string.applications_group_update
        ApplicationGroup.RECENT -> R.string.applications_group_recent
    },
)

@Composable
internal fun ApplicationGroupKey.displayLabel(): String = when (this) {
    is ApplicationGroupKey.Dynamic -> value
    ApplicationGroupKey.Installed -> stringResource(R.string.applications_filter_installed)
    ApplicationGroupKey.NotInstalled -> stringResource(R.string.applications_filter_not_installed)
    ApplicationGroupKey.UpdateAvailable -> stringResource(R.string.applications_update_available)
    ApplicationGroupKey.UpToDate -> stringResource(R.string.applications_up_to_date)
    ApplicationGroupKey.UnknownDate -> stringResource(R.string.applications_unknown_date)
}
