package com.tomasrepcik.shipwing.downloads.installation

import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.platform.AppResult

/** Converts Android's callback-driven package operations into suspending domain operations. */
interface DownloadedBuildInstaller {
    fun isShipWingPackage(packageName: String): Boolean
    suspend fun install(downloadedApkSet: DownloadedApkSet): AppResult<Unit>
    suspend fun uninstall(packageName: String): AppResult<Unit>
}
