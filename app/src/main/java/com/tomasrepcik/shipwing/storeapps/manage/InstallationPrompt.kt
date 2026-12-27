package com.tomasrepcik.shipwing.storeapps.manage

import com.tomasrepcik.shipwing.storeapps.StoreAppBuild

// Each approval has reference identity so an answer cannot approve a later retry.
sealed class InstallationPrompt(override val build: StoreAppBuild) : AppInstallationState.Active {
    class Permission(build: StoreAppBuild) : InstallationPrompt(build)
    class Cellular(build: StoreAppBuild, val sizeBytes: Long?) : InstallationPrompt(build)
    class Downgrade(build: StoreAppBuild) : InstallationPrompt(build)
}

data class InstallationAnswer(val prompt: InstallationPrompt, val approved: Boolean)
