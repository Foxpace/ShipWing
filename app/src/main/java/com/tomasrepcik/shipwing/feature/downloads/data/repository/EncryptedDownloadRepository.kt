package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.DownloadState
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import com.tomasrepcik.shipwing.feature.downloads.data.local.toDomain
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

internal class EncryptedDownloadRepository(
    private val dao: DownloadDao,
    private val catalogDao: CatalogDao,
    private val downloader: EncryptedArtifactDownloader,
    private val execution: DownloadExecutionCoordinator,
    private val retention: DownloadRetentionStore,
    private val entities: DownloadEntityFactory,
) : DownloadRepository {

    override fun observeDownloads(): Flow<AppResult<List<DownloadRecord>>> = dao.observeAll()
        .map<List<DownloadEntity>, AppResult<List<DownloadRecord>>> { downloads ->
            AppResult.Success(downloads.map(DownloadEntity::toDomain))
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(AppResult.Failure(downloadStorageError(throwable)))
        }

    override fun observeStorageBytes(): Flow<Long> = dao.observeStorageBytes()

    override suspend fun enqueueBuildDownload(build: ReleaseBuild, cellularApproved: Boolean): AppResult<String> =
        execution.onIo {
            if (build.artifactUrls.isEmpty()) return@onIo unavailableBuild()
            if (execution.cellularApprovalRequired(cellularApproved)) return@onIo cellularConfirmation(build)
            val id = UUID.randomUUID().toString()
            val entity = entities.queued(id, build)
            when (val saved = suspendAppResultOf(::downloadStorageError) { dao.upsert(entity) }) {
                is AppResult.Success -> {
                    catalogDao.updateBuildState(
                        build.identity.accountId.value,
                        build.identity.packageName,
                        build.versionCode,
                        BuildState.DOWNLOADING.name,
                        null,
                    )
                    execution.schedule { download(id, build) }
                    AppResult.Success(id)
                }
                is AppResult.Failure -> saved
            }
        }

    override suspend fun delete(downloadId: String): AppResult<Unit> =
        execution.onIo { retention.delete(downloadId) }

    override suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit> =
        execution.onIo { retention.deleteForAccount(accountId) }

    override suspend fun cleanupExpired(): AppResult<Unit> = execution.onIo(retention::cleanupExpired)

    override suspend fun eraseAll(): AppResult<Unit> = execution.onIo(retention::eraseAll)

    private suspend fun download(id: String, build: ReleaseBuild) {
        val downloaded = downloader.download(id, build)
        when (downloaded) {
            is AppResult.Success -> {
                dao.upsert(
                    entities.completed(id, build, downloaded.value.keys, downloaded.value.plaintextBytes),
                )
                catalogDao.updateBuildState(
                    build.identity.accountId.value,
                    build.identity.packageName,
                    build.versionCode,
                    BuildState.DOWNLOADED.name,
                    null,
                )
            }
            is AppResult.Failure -> fail(id, downloaded.error.userSafeMessage())
        }
    }

    private suspend fun fail(id: String, message: String) {
        val existing = dao.download(id) ?: return
        dao.upsert(existing.copy(state = DownloadState.FAILED.name, failureMessage = message))
        catalogDao.updateBuildState(
            existing.accountId,
            existing.packageName,
            existing.versionCode,
            BuildState.FAILED.name,
            message,
        )
    }

}

private fun cellularConfirmation(build: ReleaseBuild) = AppResult.Failure(
    AppError(
        code = AppErrorCode.CONFLICT,
        diagnosticMessage = "Cellular download requires one-time approval",
        context = build.downloadSizeBytes?.let { size -> mapOf("knownSizeBytes" to size.toString()) }.orEmpty() +
            ("cellularApprovalRequired" to "true"),
    ),
)

private fun unavailableBuild() = AppResult.Failure(
    AppError(AppErrorCode.NOT_FOUND, "No downloadable artifact is available for this build"),
)

private fun AppError.userSafeMessage(): String = when (code) {
    AppErrorCode.NETWORK, AppErrorCode.TIMEOUT -> "Download failed because the network was interrupted."
    AppErrorCode.UNAUTHORIZED, AppErrorCode.FORBIDDEN -> "Download authorization failed."
    AppErrorCode.STORAGE -> "The encrypted download could not be saved."
    AppErrorCode.NOT_FOUND,
    AppErrorCode.VALIDATION,
    AppErrorCode.CONFLICT,
    AppErrorCode.UNKNOWN,
    -> "Download failed. Please try again."
}

internal fun downloadStorageError(throwable: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Download storage operation failed",
    cause = throwable,
)
