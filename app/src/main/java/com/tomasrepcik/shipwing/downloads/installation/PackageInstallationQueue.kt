package com.tomasrepcik.shipwing.downloads.installation

import com.tomasrepcik.shipwing.platform.AppLogger as l
import com.tomasrepcik.shipwing.downloads.APK_VERIFICATION_REASON_CONTEXT
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.map
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.storeapps.InstallationAction
import com.tomasrepcik.shipwing.storeapps.InstalledAppsRepository
import com.tomasrepcik.shipwing.storeapps.determineInstallationAction
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

class PackageInstallationQueue(
    private val downloadRepository: DownloadRepository,
    private val verifier: DownloadedBuildVerifier,
    private val installer: DownloadedBuildInstaller,
    private val attempts: RecordInstallationAttempt,
    private val dispatchers: DispatchersProvider,
    private val installedPackages: InstalledAppsRepository,
) {
    // All Android package changes share this FIFO slot, including both halves of a downgrade.
    private val packageChanges = Semaphore(1)
    private val activeInstallationIds = ConcurrentHashMap.newKeySet<String>()

    suspend fun install(
        downloadId: String,
        releaseName: String,
        olderBuildApproved: Boolean,
    ): AppResult<PackageChange> =
        withContext(dispatchers.io) {
            if (!activeInstallationIds.add(downloadId)) {
                return@withContext AppResult.Failure(AppError(AppErrorCode.CONFLICT, "Installation is already active"))
            }
            try {
                installWhenReady(downloadId, releaseName, olderBuildApproved)
            } finally {
                activeInstallationIds.remove(downloadId)
            }
        }

    private suspend fun installWhenReady(
        downloadId: String,
        releaseName: String,
        olderBuildApproved: Boolean,
    ): AppResult<PackageChange> = packageChanges.withPermit {
        downloadRepository.downloadedApkSet(downloadId).then { apkSet ->
            if (apkSet == null) createMissingDownloadedApkSetFailure()
            else installDownloadedBuild(apkSet, releaseName, olderBuildApproved)
        }
    }

    suspend fun uninstall(packageName: String): AppResult<PackageChange> = withContext(dispatchers.io) {
        packageChanges.withPermit {
            val change = uninstallPackage(packageName)
            installedPackages.refreshPackage(packageName).recordFailure("refreshUninstalledApp")
            change.map { PackageChange.UNINSTALLED }
        }
    }

    private suspend fun uninstallPackage(packageName: String): AppResult<Unit> {
        if (installer.isShipWingPackage(packageName)) {
            return AppResult.Failure(AppError(AppErrorCode.CONFLICT, "Cannot uninstall ShipWing"))
        }
        return installer.uninstall(packageName)
    }

    private suspend fun installDownloadedBuild(
        queuedApkSet: DownloadedApkSet,
        releaseName: String,
        olderBuildApproved: Boolean,
    ): AppResult<PackageChange> {
        val downloadedApkSet = queuedApkSet.copy(
            installedVersionCode = installedPackages.versionCode(queuedApkSet.storeAppPackageId.packageName),
        )
        val installAction = determineInstallationAction(
            downloadedApkSet.versionCode,
            downloadedApkSet.installedVersionCode,
        )
        if (installAction == InstallationAction.DOWNGRADE && !olderBuildApproved) {
            return AppResult.Success(PackageChange.AWAITING_DOWNGRADE_APPROVAL)
        }

        l.d("Verifying the APK set before installation.", installAction)
        val result = verifier.verifyInstallable(downloadedApkSet).then {
            l.d("APK set verification passed.")
            val change = installVerifiedDownload(downloadedApkSet, installAction)
            // Even a failed downgrade may have uninstalled the original app.
            installedPackages.refreshPackage(downloadedApkSet.storeAppPackageId.packageName)
                .recordFailure("refreshInstalledApp")
            change
        }

        when {
            result is AppResult.Success -> recordSuccessfulUse(downloadedApkSet.id)
            result is AppResult.Failure && result.error.isApkVerificationFailure() ->
                recordApkSetNotInstallable(downloadedApkSet.id, result.error)
        }

        attempts.record(downloadedApkSet, installAction, releaseName, result)
        return result.map { PackageChange.INSTALLED }
    }

    private suspend fun recordSuccessfulUse(downloadId: String) {
        val downloadUsageWriteResult = downloadRepository.markInstalled(downloadId)
        if (downloadUsageWriteResult is AppResult.Failure) {
            downloadUsageWriteResult.error.recordFailure(operation = "recordSuccessfulInstallation")
        }
    }

    private suspend fun recordApkSetNotInstallable(downloadId: String, verificationError: AppError) {
        val installabilityWriteResult = downloadRepository.markNotInstallable(downloadId, verificationError)
        if (installabilityWriteResult is AppResult.Failure) {
            installabilityWriteResult.error.recordFailure(operation = "recordApkSetNotInstallable")
        }
    }

    private suspend fun installVerifiedDownload(
        downloadedApkSet: DownloadedApkSet,
        installAction: InstallationAction,
    ): AppResult<Unit> = if (installAction == InstallationAction.DOWNGRADE) {
        uninstallPackage(downloadedApkSet.storeAppPackageId.packageName).then {
            installer.install(downloadedApkSet)
        }
    } else {
        installer.install(downloadedApkSet)
    }
}

private fun AppError.isApkVerificationFailure(): Boolean = context[APK_VERIFICATION_REASON_CONTEXT] != null

private fun <T> createMissingDownloadedApkSetFailure(): AppResult<T> = AppResult.Failure(
    AppError(AppErrorCode.NOT_FOUND, "A complete downloaded APK set does not exist"),
)
