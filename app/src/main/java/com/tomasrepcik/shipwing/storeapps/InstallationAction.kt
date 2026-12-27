package com.tomasrepcik.shipwing.storeapps

enum class InstallationAction { INSTALL, UPDATE, REINSTALL, DOWNGRADE }

fun determineInstallationAction(versionCode: Long, installedVersionCode: Long?): InstallationAction = when {
    installedVersionCode == null -> InstallationAction.INSTALL
    versionCode > installedVersionCode -> InstallationAction.UPDATE
    versionCode == installedVersionCode -> InstallationAction.REINSTALL
    else -> InstallationAction.DOWNGRADE
}
