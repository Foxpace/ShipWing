package com.tomasrepcik.shipwing.feature.downloads.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.downloads.domain.model.DownloadedApkSet

/** Isolates APK inspection and Android signing rules from the installation intention. */
interface DownloadedBuildVerifier {
    fun verifyInstallable(downloadedApkSet: DownloadedApkSet): AppResult<Unit>
}

/** Converts Android's callback-driven package operations into suspending domain operations. */
interface DownloadedBuildInstaller {
    fun isShipWingPackage(packageName: String): Boolean
    suspend fun install(downloadedApkSet: DownloadedApkSet): AppResult<Unit>
    suspend fun uninstall(packageName: String): AppResult<Unit>
}

class DownloadedBuildInstallation(
    private val verifier: DownloadedBuildVerifier,
    private val installer: DownloadedBuildInstaller,
) {
    fun verifyInstallable(downloadedApkSet: DownloadedApkSet): AppResult<Unit> =
        verifier.verifyInstallable(downloadedApkSet)

    fun isShipWingPackage(packageName: String): Boolean = installer.isShipWingPackage(packageName)

    suspend fun install(downloadedApkSet: DownloadedApkSet): AppResult<Unit> = installer.install(downloadedApkSet)

    suspend fun uninstall(packageName: String): AppResult<Unit> = installer.uninstall(packageName)
}
