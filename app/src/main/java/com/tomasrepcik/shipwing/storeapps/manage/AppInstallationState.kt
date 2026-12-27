package com.tomasrepcik.shipwing.storeapps.manage

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild

sealed interface AppInstallationState {
    val build: StoreAppBuild? get() = null
    val isBusy: Boolean get() = this is Active

    sealed interface Active : AppInstallationState

    data class Preparing(override val build: StoreAppBuild) : Active
    data class Downloading(override val build: StoreAppBuild, val bytes: Long, val totalBytes: Long?) : Active
    data class Installing(override val build: StoreAppBuild) : Active
    data object Uninstalling : Active

    data class Installed(override val build: StoreAppBuild) : AppInstallationState
    data object Uninstalled : AppInstallationState
    data class Cancelled(override val build: StoreAppBuild?) : AppInstallationState
    data class Failed(override val build: StoreAppBuild?, val error: AppError) : AppInstallationState
}
