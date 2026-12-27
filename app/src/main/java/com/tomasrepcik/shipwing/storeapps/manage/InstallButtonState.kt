package com.tomasrepcik.shipwing.storeapps.manage

import com.tomasrepcik.shipwing.storeapps.InstallationAction
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.determineInstallationAction

data class InstallButtonState(
    val action: InstallationAction,
    val enabled: Boolean,
    val showProgress: Boolean,
    val progress: Float?,
    val isLatest: Boolean,
) {
    val isPrimary: Boolean
        get() = when (action) {
            InstallationAction.INSTALL, InstallationAction.UPDATE -> isLatest
            InstallationAction.REINSTALL, InstallationAction.DOWNGRADE -> false
        }
}

fun StoreAppBuild.installButton(
    installedVersion: Long?,
    installation: AppInstallationState?,
    removingDownload: Boolean = false,
    isLatest: Boolean = true,
): InstallButtonState {
    val busy = installation?.isBusy == true
    val active = busy && installation.build?.id == id
    val download = installation as? AppInstallationState.Downloading
    val total = download?.totalBytes?.takeIf { it > 0 }
    val progress = if (active && total != null) {
        (download.bytes.toFloat() / total).coerceIn(0f, 1f)
    } else {
        null
    }
    return InstallButtonState(
        action = determineInstallationAction(versionCode, installedVersion),
        enabled = !busy && !removingDownload,
        showProgress = active,
        progress = progress,
        isLatest = isLatest,
    )
}
