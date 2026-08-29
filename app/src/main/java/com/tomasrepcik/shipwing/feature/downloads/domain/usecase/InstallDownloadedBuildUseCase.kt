package com.tomasrepcik.shipwing.feature.downloads.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppDiagnostics
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.then
import com.tomasrepcik.shipwing.core.model.InstallationAction
import com.tomasrepcik.shipwing.core.model.InstallationAttempt
import com.tomasrepcik.shipwing.core.model.InstallationResult
import com.tomasrepcik.shipwing.feature.downloads.domain.model.DownloadedApkSet
import com.tomasrepcik.shipwing.feature.downloads.domain.model.APK_VERIFICATION_REASON_CONTEXT
import com.tomasrepcik.shipwing.feature.downloads.domain.model.PACKAGE_OPERATION_CANCELLED_CONTEXT
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildInstallation
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class InstallDownloadedBuildUseCase(
    private val downloadRepository: DownloadRepository,
    private val downloadedBuildInstallation: DownloadedBuildInstallation,
    private val historyRepository: HistoryRepository,
    applicationScope: CoroutineScope,
    private val dispatchers: DispatchersProvider,
    private val clock: Clock,
) {
    private val pendingInstallationCommands = Channel<InstallationCommand>(Channel.UNLIMITED)
    private val activeInstallationIds = ConcurrentHashMap.newKeySet<String>()

    init {
        applicationScope.launch(dispatchers.io) {
            for (installationCommand in pendingInstallationCommands) processNextInstallation(installationCommand)
        }
    }

    suspend fun install(downloadId: String): AppResult<InstallDownloadedBuildResult> = withContext(dispatchers.io) {
        when (val downloadedApkSetResult = downloadRepository.downloadedApkSet(downloadId)) {
            is AppResult.Failure -> downloadedApkSetResult
            is AppResult.Success -> prepareInstallation(downloadedApkSetResult.value)
        }
    }

    suspend fun installOlderBuild(downloadId: String): AppResult<Unit> = withContext(dispatchers.io) {
        when (val downloadedApkSetResult = downloadRepository.downloadedApkSet(downloadId)) {
            is AppResult.Failure -> downloadedApkSetResult
            is AppResult.Success -> prepareOlderBuildInstallation(downloadedApkSetResult.value)
        }
    }

    private suspend fun prepareInstallation(
        downloadedApkSet: DownloadedApkSet?,
    ): AppResult<InstallDownloadedBuildResult> {
        downloadedApkSet ?: return createMissingDownloadedApkSetFailure()

        val installAction = downloadedApkSet.determineInstallAction()

        if (installAction == InstallationAction.DOWNGRADE) {
            return AppResult.Success(InstallDownloadedBuildResult.REQUIRES_OLDER_BUILD_CONFIRMATION)
        }

        if (activeInstallationIds.add(downloadedApkSet.id)) {
            pendingInstallationCommands.send(InstallationCommand(downloadedApkSet, installAction))
        }

        return AppResult.Success(InstallDownloadedBuildResult.STARTED)
    }

    private suspend fun prepareOlderBuildInstallation(downloadedApkSet: DownloadedApkSet?): AppResult<Unit> {
        return when {
            downloadedApkSet == null -> createMissingDownloadedApkSetFailure()
            downloadedBuildInstallation.isShipWingPackage(downloadedApkSet.storeAppPackageId.packageName) ->
                AppResult.Failure(
                    AppError(AppErrorCode.CONFLICT, "ShipWing cannot uninstall its own package"),
                )
            downloadedApkSet.determineInstallAction() != InstallationAction.DOWNGRADE -> AppResult.Failure(
                AppError(AppErrorCode.CONFLICT, "The selected build is no longer older than the installed build"),
            )
            else -> {
                if (activeInstallationIds.add(downloadedApkSet.id)) {
                    pendingInstallationCommands.send(
                        InstallationCommand(downloadedApkSet, InstallationAction.DOWNGRADE),
                    )
                }

                AppResult.Success(Unit)
            }
        }
    }

    private suspend fun processNextInstallation(installationCommand: InstallationCommand) {
        try {
            completeInstallation(installationCommand)
        } finally {
            activeInstallationIds.remove(installationCommand.downloadedApkSet.id)
        }
    }

    private suspend fun completeInstallation(installationCommand: InstallationCommand) {
        val downloadedApkSet = installationCommand.downloadedApkSet
        val result = downloadedBuildInstallation.verifyInstallable(downloadedApkSet).then {
            installVerifiedDownload(downloadedApkSet, installationCommand.installAction)
        }

        when {
            result is AppResult.Success -> recordSuccessfulUse(downloadedApkSet.id)
            result is AppResult.Failure && result.error.isApkVerificationFailure() ->
                recordApkSetNotInstallable(downloadedApkSet.id, result.error)
        }

        val historyWriteResult = historyRepository.record(
            downloadedApkSet.installationAttempt(installationCommand.installAction, result),
        )

        if (historyWriteResult is AppResult.Failure) {
            AppDiagnostics.recordError(historyWriteResult.error, operation = "recordInstallationHistory")
        }
    }

    private suspend fun recordSuccessfulUse(downloadId: String) {
        val downloadUsageWriteResult = downloadRepository.markInstalled(downloadId)
        if (downloadUsageWriteResult is AppResult.Failure) {
            AppDiagnostics.recordError(downloadUsageWriteResult.error, operation = "recordSuccessfulInstallation")
        }
    }

    private suspend fun recordApkSetNotInstallable(downloadId: String, verificationError: AppError) {
        val installabilityWriteResult = downloadRepository.markNotInstallable(downloadId, verificationError)
        if (installabilityWriteResult is AppResult.Failure) {
            AppDiagnostics.recordError(installabilityWriteResult.error, operation = "recordApkSetNotInstallable")
        }
    }

    private suspend fun installVerifiedDownload(
        downloadedApkSet: DownloadedApkSet,
        installAction: InstallationAction,
    ): AppResult<Unit> = if (installAction == InstallationAction.DOWNGRADE) {
        downloadedBuildInstallation.uninstall(downloadedApkSet.storeAppPackageId.packageName).then {
            downloadedBuildInstallation.install(downloadedApkSet)
        }
    } else {
        downloadedBuildInstallation.install(downloadedApkSet)
    }

    private fun DownloadedApkSet.determineInstallAction(): InstallationAction =
        when (val currentInstalledVersion = installedVersionCode) {
            null -> InstallationAction.INSTALL
            else -> when {
                versionCode > currentInstalledVersion -> InstallationAction.UPDATE
                versionCode == currentInstalledVersion -> InstallationAction.REINSTALL
                else -> InstallationAction.DOWNGRADE
            }
        }

    private fun DownloadedApkSet.installationAttempt(
        installAction: InstallationAction,
        result: AppResult<Unit>,
    ): InstallationAttempt {
        val installationError = (result as? AppResult.Failure)?.error

        return InstallationAttempt(
            storeAppPackageId = storeAppPackageId,
            storeAppName = storeAppName,
            track = track,
            releaseName = "Version $versionCode",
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

private fun AppError.isApkVerificationFailure(): Boolean = context[APK_VERIFICATION_REASON_CONTEXT] != null

private fun <T> createMissingDownloadedApkSetFailure(): AppResult<T> = AppResult.Failure(
    AppError(AppErrorCode.NOT_FOUND, "A complete downloaded APK set does not exist"),
)

private data class InstallationCommand(
    val downloadedApkSet: DownloadedApkSet,
    val installAction: InstallationAction,
)
