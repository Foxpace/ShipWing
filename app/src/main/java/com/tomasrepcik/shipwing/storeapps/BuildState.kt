package com.tomasrepcik.shipwing.storeapps

enum class BuildState {
    AVAILABLE,
    DOWNLOADING,
    DOWNLOADED,
    INSTALLED,
    UPDATE,
    REINSTALL,
    DOWNGRADE,
    INCOMPATIBLE,
    UNAVAILABLE,
    FAILED,
}

private val TERMINAL_STORED_BUILD_STATES = setOf(
    BuildState.INCOMPATIBLE,
    BuildState.UNAVAILABLE,
    BuildState.FAILED,
)

internal fun inferObservedBuildState(
    storedState: BuildState,
    versionCode: Long,
    installedVersionCode: Long?,
    hasDownloadedApkSet: Boolean,
): BuildState {
    if (storedState in TERMINAL_STORED_BUILD_STATES) return storedState

    val action = determineInstallationAction(versionCode, installedVersionCode)
    if (hasDownloadedApkSet && action != InstallationAction.REINSTALL) return BuildState.DOWNLOADED

    return when (action) {
        InstallationAction.INSTALL -> BuildState.AVAILABLE
        InstallationAction.UPDATE -> BuildState.UPDATE
        InstallationAction.REINSTALL -> BuildState.INSTALLED
        InstallationAction.DOWNGRADE -> BuildState.DOWNGRADE
    }
}
