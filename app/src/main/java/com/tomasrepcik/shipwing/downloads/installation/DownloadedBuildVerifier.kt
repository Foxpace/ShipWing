package com.tomasrepcik.shipwing.downloads.installation

import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.platform.AppResult

/** Isolates APK inspection and Android signing rules from the installation intention. */
interface DownloadedBuildVerifier {
    fun verifyInstallable(downloadedApkSet: DownloadedApkSet): AppResult<Unit>
}
