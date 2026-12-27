package com.tomasrepcik.shipwing.downloads.storage

import androidx.room.withTransaction
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.downloads.APK_VERIFICATION_REASON_CONTEXT
import com.tomasrepcik.shipwing.downloads.ApkSetDownload
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.downloads.DownloadStart
import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.downloads.transfer.ActiveDownloadOperation
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.platform.emitFailureOrThrowCancellation
import com.tomasrepcik.shipwing.platform.map
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.storeapps.ApkAvailability
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppBuildStateUpdate
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

internal class RoomDownloadRepository(
    private val localDatabase: ShipWingDatabase,
    private val activeDownloadOperation: ActiveDownloadOperation,
    private val downloadedApkSetCleanup: DownloadedApkSetCleanup,
    private val dispatchers: DispatchersProvider,
    private val clock: Clock,
) : DownloadRepository {
    private val localDownloadedApkSets = localDatabase.downloadedApkSetDao()
    private val localStoreApps = localDatabase.storeAppDao()

    override fun observeDownloads(): Flow<AppResult<List<ApkSetDownload>>> = combine(
        localDownloadedApkSets.observeAll(),
        activeDownloadOperation.activeDownloads,
    ) { localDownloadedApkSets, activeDownloads ->
        val mergedDownloads = localDownloadedApkSets
            .associate { localDownloadedApkSet ->
                localDownloadedApkSet.downloadId to localDownloadedApkSet.toDomain()
            }
            .toMutableMap()

        mergedDownloads.putAll(activeDownloads)

        val downloadObservation: AppResult<List<ApkSetDownload>> =
            AppResult.Success(mergedDownloads.values.sortedByDescending(ApkSetDownload::versionCode))

        downloadObservation
    }.catch { throwable -> emitFailureOrThrowCancellation(throwable, ::mapDownloadStorageError) }

    override fun observeStorageBytes(): Flow<Long> = localDownloadedApkSets.observeStorageBytes()

    override suspend fun downloadBuild(build: StoreAppBuild, cellularApproved: Boolean): AppResult<DownloadStart> =
        activeDownloadOperation.start(build, cellularApproved)

    override suspend fun downloadedApkSet(
        downloadId: String,
    ): AppResult<DownloadedApkSet?> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapDownloadStorageError) {
            localDownloadedApkSets.downloadedApkSet(downloadId)
        }.then { saved ->
            if (saved == null || saved.rejected) return@then AppResult.Success(null)
            saved.storedApkFileKeys().map { keys ->
                if (keys.isEmpty()) null else saved.toDownloadedApkSet(keys)
            }
        }
    }

    override suspend fun markInstalled(downloadId: String): AppResult<Unit> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapDownloadStorageError) {
            localDownloadedApkSets.markUsed(downloadId, clock.millis())
        }.then { updated ->
            if (updated > 0) AppResult.Success(Unit)
            else AppResult.Failure(
                AppError(AppErrorCode.STORAGE, "Downloaded APK set disappeared before installation completed"),
            )
        }
    }

    override suspend fun markNotInstallable(downloadId: String, error: AppError): AppResult<Unit> =
        withContext(dispatchers.io) {
            runSuspendAsAppResult(::mapDownloadStorageError) {
                val localDownloadedApkSet = localDownloadedApkSets.downloadedApkSet(downloadId)
                    ?: return@runSuspendAsAppResult


                val rejection = StoreAppBuildStateUpdate(
                    accountId = localDownloadedApkSet.accountId,
                    packageName = localDownloadedApkSet.packageName,
                    track = localDownloadedApkSet.track,
                    versionCode = localDownloadedApkSet.versionCode,
                    apkAvailability = ApkAvailability.INCOMPATIBLE,
                    stateExplanation = error.context[APK_VERIFICATION_REASON_CONTEXT],
                )
                localDatabase.withTransaction {
                    localDownloadedApkSets.reject(downloadId)
                    localStoreApps.updateBuildState(rejection)
                }
            }
        }

    override suspend fun cancel(downloadId: String): AppResult<Unit> {
        activeDownloadOperation.cancel(downloadId)
        return AppResult.Success(Unit)
    }

    override suspend fun delete(downloadId: String): AppResult<Unit> =
        withContext(dispatchers.io) { downloadedApkSetCleanup.delete(downloadId) }

    override suspend fun cancelDownloadsForAccount(accountId: AccountId): AppResult<Unit> {
        activeDownloadOperation.cancelForAccount(accountId)
        return AppResult.Success(Unit)
    }

    override suspend fun cleanupExpired(): AppResult<Unit> =
        withContext(dispatchers.io) { downloadedApkSetCleanup.cleanupExpired() }

    override suspend fun eraseAll(): AppResult<Unit> {
        activeDownloadOperation.cancelAll()
        return withContext(dispatchers.io) { downloadedApkSetCleanup.eraseAll() }
    }
}

private fun DownloadedApkSetEntity.toDownloadedApkSet(
    localApkFileKeys: List<StoredApkFileKey>,
) = DownloadedApkSet(
    id = downloadId,
    storeAppPackageId = StoreAppPackageId(AccountId(accountId), packageName),
    storeAppName = storeAppName,
    track = track,
    versionCode = versionCode,
    storedApkFileKeys = localApkFileKeys,
    expectedCertificateSha256 = expectedCertificateSha256,
    installedVersionCode = null,
)

internal fun mapDownloadStorageError(cause: Throwable) = AppError(
    AppErrorCode.STORAGE,
    "Download persistence failed",
    cause,
)
