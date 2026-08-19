package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.model.DownloadState
import com.tomasrepcik.shipwing.core.model.InstallAction
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import com.tomasrepcik.shipwing.feature.downloads.data.local.artifactKeys
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationRequest
import com.tomasrepcik.shipwing.feature.downloads.domain.usecase.ProcessInstallationRequestUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class PackageInstallerInstallationRepository(
    private val dao: DownloadDao,
    private val catalogDao: CatalogDao,
    private val packageInstaller: AndroidPackageInstaller,
    private val processInstallation: ProcessInstallationRequestUseCase,
    private val applicationScope: CoroutineScope,
    private val dispatchers: DispatchersProvider,
) : InstallationRepository {
    private val queue = Channel<InstallationRequest>(Channel.UNLIMITED)

    init {
        applicationScope.launch(dispatchers.io) {
            for (request in queue) processInstallation(request)
        }
    }

    override suspend fun enqueue(downloadId: String): AppResult<Unit> = withContext(dispatchers.io) {
        val download = validatedDownload(downloadId) ?: return@withContext missingDownload()
        val action = installAction(download)
        if (action == InstallAction.DOWNGRADE) return@withContext downgradeConfirmation(download)
        queue.send(download.installationRequest(action))
        AppResult.Success(Unit)
    }

    override suspend fun enqueueConfirmedDowngrade(downloadId: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            val download = validatedDownload(downloadId) ?: return@withContext missingDownload()
            if (packageInstaller.isOwnPackage(download.packageName)) {
                return@withContext AppResult.Failure(
                    AppError(AppErrorCode.CONFLICT, "ShipWing cannot uninstall its own package"),
                )
            }
            if (installAction(download) != InstallAction.DOWNGRADE) {
                return@withContext AppResult.Failure(
                    AppError(AppErrorCode.CONFLICT, "The selected build is no longer a downgrade"),
                )
            }
            queue.send(download.installationRequest(InstallAction.DOWNGRADE))
            AppResult.Success(Unit)
        }

    private suspend fun validatedDownload(downloadId: String): DownloadEntity? {
        val download = dao.download(downloadId) ?: return null
        return download.takeIf { entity ->
            entity.state == DownloadState.DOWNLOADED.name && entity.artifactKeys().isNotEmpty()
        }
    }

    private suspend fun installAction(download: DownloadEntity): InstallAction {
        val installed = catalogDao.application(download.accountId, download.packageName)?.installedVersionCode
            ?: return InstallAction.INSTALL
        return when {
            download.versionCode > installed -> InstallAction.UPDATE
            download.versionCode == installed -> InstallAction.REINSTALL
            else -> InstallAction.DOWNGRADE
        }
    }

    private fun downgradeConfirmation(download: DownloadEntity) = AppResult.Failure(
        AppError(
            AppErrorCode.CONFLICT,
            "Downgrade requires confirmed uninstall before installation",
            context = mapOf(
                "downgradeConfirmationRequired" to "true",
                "packageName" to download.packageName,
            ),
        ),
    )

    private fun missingDownload() = AppResult.Failure(
        AppError(AppErrorCode.NOT_FOUND, "A complete downloaded APK set does not exist"),
    )

}

private fun DownloadEntity.installationRequest(action: InstallAction) = InstallationRequest(
    downloadId = id,
    packageName = packageName,
    action = action,
)
