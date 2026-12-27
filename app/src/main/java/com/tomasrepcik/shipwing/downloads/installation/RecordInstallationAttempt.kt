package com.tomasrepcik.shipwing.downloads.installation

import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.downloads.PACKAGE_OPERATION_CANCELLED_CONTEXT
import com.tomasrepcik.shipwing.history.HistoryRepository
import com.tomasrepcik.shipwing.history.InstallationAttempt
import com.tomasrepcik.shipwing.history.InstallationResult
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.storeapps.InstallationAction
import java.time.Clock

class RecordInstallationAttempt(private val history: HistoryRepository, private val clock: Clock) {
    suspend fun record(
        download: DownloadedApkSet,
        action: InstallationAction,
        releaseName: String,
        result: AppResult<Unit>,
    ) {
        val attempt = download.installationAttempt(action, releaseName, result)
        history.record(attempt).recordFailure("recordInstallationHistory")
    }

    private fun DownloadedApkSet.installationAttempt(
        installAction: InstallationAction,
        releaseName: String,
        result: AppResult<Unit>,
    ): InstallationAttempt {
        val installationError = (result as? AppResult.Failure)?.error

        return InstallationAttempt(
            storeAppPackageId = storeAppPackageId,
            storeAppName = storeAppName,
            track = track,
            releaseName = releaseName,
            versionCode = versionCode,
            occurredAt = clock.instant(),
            action = installAction,
            result = when {
                result is AppResult.Success -> InstallationResult.COMPLETED
                installationError?.context?.get(PACKAGE_OPERATION_CANCELLED_CONTEXT) == "true" ->
                    InstallationResult.CANCELLED
                else -> InstallationResult.FAILED
            },
            error = installationError,
        )
    }
}
