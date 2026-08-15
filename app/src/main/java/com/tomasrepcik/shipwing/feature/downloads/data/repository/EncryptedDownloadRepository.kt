package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.DownloadState
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.network.NetworkPolicy
import com.tomasrepcik.shipwing.core.network.toNetworkError
import com.tomasrepcik.shipwing.core.security.ArtifactMetadata
import com.tomasrepcik.shipwing.core.security.EncryptedArtifactStore
import com.tomasrepcik.shipwing.feature.accounts.data.remote.AccessTokenProvider
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import com.tomasrepcik.shipwing.feature.downloads.data.mapper.toDomain
import com.tomasrepcik.shipwing.feature.downloads.data.remote.ArtifactDownloadService
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import java.time.Clock
import java.time.Duration
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray

@Suppress("TooManyFunctions", "LongParameterList")
class EncryptedDownloadRepository(
    private val dao: DownloadDao,
    private val catalogDao: CatalogDao,
    private val service: ArtifactDownloadService,
    private val tokens: AccessTokenProvider,
    private val store: EncryptedArtifactStore,
    private val networkPolicy: NetworkPolicy,
    private val applicationScope: CoroutineScope,
    private val dispatchers: DispatchersProvider,
    private val clock: Clock = Clock.systemUTC(),
) : DownloadRepository {
    private val downloadSlots = Semaphore(MAX_CONCURRENT_DOWNLOADS)

    override fun observeDownloads(): Flow<AppResult<List<DownloadRecord>>> = dao.observeAll()
        .map<List<DownloadEntity>, AppResult<List<DownloadRecord>>> { downloads ->
            AppResult.Success(downloads.map(DownloadEntity::toDomain))
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(AppResult.Failure(storageError(throwable)))
        }

    override fun observeStorageBytes(): Flow<Long> = dao.observeStorageBytes()

    override suspend fun request(build: ReleaseBuild, cellularApproved: Boolean): AppResult<String> =
        withContext(dispatchers.io) {
            if (build.artifactUrls.isEmpty()) return@withContext unavailableBuild()
            if (networkPolicy.isCellular() && !cellularApproved) return@withContext cellularConfirmation(build)
            val id = UUID.randomUUID().toString()
            val entity = build.toQueuedEntity(id)
            when (val saved = suspendAppResultOf(::storageError) { dao.upsert(entity) }) {
                is AppResult.Success -> {
                    catalogDao.updateBuildState(
                        build.identity.accountId.value,
                        build.identity.packageName,
                        build.versionCode,
                        BuildState.DOWNLOADING.name,
                        null,
                    )
                    applicationScope.launch(dispatchers.io) { downloadSlots.withPermit { download(id, build) } }
                    AppResult.Success(id)
                }
                is AppResult.Failure -> saved
            }
        }

    override suspend fun delete(downloadId: String): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) {
            val files = dao.download(downloadId)?.encryptedFiles().orEmpty()
            files.forEach { fileName ->
                check(store.delete(fileName) is AppResult.Success) { "Artifact deletion failed" }
            }
            dao.download(downloadId)?.let { download -> restoreCatalogState(download) }
            dao.delete(downloadId)
        }
    }

    override suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) {
            dao.forAccount(accountId.value).flatMap { download -> download.encryptedFiles() }.forEach { fileName ->
                check(store.delete(fileName) is AppResult.Success) { "Account artifact deletion failed" }
            }
            dao.deleteForAccount(accountId.value)
        }
    }

    override suspend fun cleanupExpired(): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) {
            val cutoff = clock.instant().minus(Duration.ofDays(RETENTION_DAYS)).toEpochMilli()
            val expired = dao.expired(cutoff)
            expired.flatMap { download -> download.encryptedFiles() }.forEach { fileName ->
                check(store.delete(fileName) is AppResult.Success) { "Expired artifact deletion failed" }
            }
            expired.forEach { download -> restoreCatalogState(download) }
            dao.deleteExpired(cutoff)
        }
    }

    override suspend fun eraseAll(): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) {
            check(store.clear() is AppResult.Success) { "Artifact storage erase failed" }
            dao.deleteAll()
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun download(id: String, build: ReleaseBuild) {
        val metadata = ArtifactMetadata(
            accountId = build.identity.accountId.value,
            packageName = build.identity.packageName,
            versionCode = build.versionCode,
            expectedDigest = build.expectedCertificateSha256.orEmpty(),
        )
        val token = when (val result = tokens.token(build.identity.accountId)) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> return fail(id, result.error.userSafeMessage())
        }
        val files = mutableListOf<String>()
        var totalDownloaded = 0L
        try {
            build.artifactUrls.forEachIndexed { index, url ->
                val response = service.download(url, "Bearer $token")
                response.use { body ->
                    val fileName = "$id-$index.swa"
                    val stored = store.write(fileName, metadata, body.byteStream()) { artifactBytes ->
                        dao.updateProgress(id, totalDownloaded + artifactBytes)
                    }
                    when (stored) {
                        is AppResult.Success -> {
                            files += stored.value.fileName
                            totalDownloaded += stored.value.plaintextBytes
                        }
                        is AppResult.Failure -> throw DownloadStorageException(
                            stored.error.diagnosticMessage,
                            stored.error.cause,
                        )
                    }
                }
            }
            dao.upsert(build.toCompletedEntity(id, files, totalDownloaded, clock.millis()))
            catalogDao.updateBuildState(
                build.identity.accountId.value,
                build.identity.packageName,
                build.versionCode,
                BuildState.DOWNLOADED.name,
                null,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            files.forEach(store::delete)
            fail(id, exception.toNetworkError("APK download").userSafeMessage())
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

    private suspend fun restoreCatalogState(download: DownloadEntity) {
        val installed = catalogDao.application(download.accountId, download.packageName)?.installedVersionCode
        val state = when {
            installed == null -> BuildState.AVAILABLE
            download.versionCode == installed -> BuildState.INSTALLED
            download.versionCode > installed -> BuildState.UPDATE
            else -> BuildState.DOWNGRADE
        }
        catalogDao.updateBuildState(
            download.accountId,
            download.packageName,
            download.versionCode,
            state.name,
            null,
        )
    }

    private fun ReleaseBuild.toQueuedEntity(id: String) = DownloadEntity(
        id = id,
        accountId = identity.accountId.value,
        packageName = identity.packageName,
        applicationName = applicationName,
        track = track,
        versionCode = versionCode,
        state = DownloadState.QUEUED.name,
        bytesDownloaded = 0,
        totalBytes = downloadSizeBytes,
        encryptedFileName = null,
        expectedDigest = expectedCertificateSha256,
        lastUsedAtEpochMillis = clock.millis(),
        failureMessage = null,
    )

    private fun ReleaseBuild.toCompletedEntity(
        id: String,
        files: List<String>,
        bytes: Long,
        completedAt: Long,
    ) = toQueuedEntity(id).copy(
        state = DownloadState.DOWNLOADED.name,
        bytesDownloaded = bytes,
        totalBytes = bytes,
        encryptedFileName = JSONArray(files).toString(),
        lastUsedAtEpochMillis = completedAt,
    )

    private fun DownloadEntity.encryptedFiles(): List<String> {
        if (encryptedFileName.isNullOrBlank()) return emptyList()
        val array = JSONArray(encryptedFileName)
        return List(array.length(), array::getString)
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

    private fun storageError(throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Download storage operation failed",
        cause = throwable,
    )

    private class DownloadStorageException(message: String, cause: Throwable?) : IllegalStateException(message, cause)

    companion object {
        private const val MAX_CONCURRENT_DOWNLOADS = 3
        private const val RETENTION_DAYS = 14L
    }
}
