package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.InstallResult
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationRequest
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationWorkflow
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.InstallationAttempt
import java.time.Clock

internal class RoomInstallationWorkflow(
    private val downloads: DownloadDao,
    private val catalog: CatalogDao,
    private val verifier: ApkSetVerifier,
    private val installer: AndroidPackageInstaller,
    private val history: HistoryRepository,
    private val clock: Clock = Clock.systemUTC(),
) : InstallationWorkflow {
    override suspend fun verify(request: InstallationRequest): AppResult<Unit> {
        val download = downloads.download(request.downloadId) ?: return missingDownload()
        val verification = verifier.verify(download)
        if (verification is AppResult.Failure) persistVerificationFailure(download, verification.error)
        return verification
    }

    override suspend fun uninstall(packageName: String): AppResult<Unit> = installer.uninstall(packageName)

    override suspend fun install(downloadId: String): AppResult<Unit> =
        downloads.download(downloadId)?.let { installer.install(it) } ?: missingDownload()

    override suspend fun complete(request: InstallationRequest): AppResult<Unit> {
        val download = downloads.download(request.downloadId) ?: return missingDownload()
        downloads.markUsed(download.id, clock.millis())
        catalog.markInstalled(download.accountId, download.packageName, download.versionCode)
        catalog.markReleaseInstalled(download.accountId, download.packageName, download.versionCode)
        return AppResult.Success(Unit)
    }

    override suspend fun record(
        request: InstallationRequest,
        result: AppResult<Unit>,
    ): AppResult<Unit> {
        val download = downloads.download(request.downloadId) ?: return missingDownload()
        val error = (result as? AppResult.Failure)?.error
        return history.record(
            InstallationAttempt(
                identity = AppIdentity(AccountId(download.accountId), download.packageName),
                applicationName = download.applicationName,
                track = download.track,
                releaseName = "Version ${download.versionCode}",
                versionCode = download.versionCode,
                action = request.action,
                result = when {
                    result is AppResult.Success -> InstallResult.COMPLETED
                    error?.context?.get(PACKAGE_OPERATION_CANCELLED_CONTEXT) == "true" -> InstallResult.CANCELLED
                    else -> InstallResult.FAILED
                },
                error = error,
            ),
        )
    }

    private suspend fun persistVerificationFailure(download: DownloadEntity, error: AppError) {
        val reason = error.context[ApkSetVerifier.VERIFICATION_REASON_CONTEXT]
            ?.let { value -> ApkVerificationReason.entries.firstOrNull { it.name == value } }
        catalog.updateBuildState(
            download.accountId,
            download.packageName,
            download.versionCode,
            BuildState.INCOMPATIBLE.name,
            reason?.explanation ?: "The downloaded APK failed compatibility or integrity verification.",
        )
    }
}

private fun missingDownload(): AppResult.Failure = AppResult.Failure(
    AppError(AppErrorCode.NOT_FOUND, "A complete downloaded APK set does not exist"),
)
