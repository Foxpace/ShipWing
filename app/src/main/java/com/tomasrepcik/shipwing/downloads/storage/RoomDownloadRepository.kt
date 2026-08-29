package com.tomasrepcik.shipwing.downloads.storage

import androidx.room.withTransaction
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.emitFailureOrThrowCancellation
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.BuildState
import com.tomasrepcik.shipwing.downloads.ApkSetDownload
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.downloads.storage.storedApkFileKeys
import com.tomasrepcik.shipwing.downloads.storage.toDomain
import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.downloads.APK_VERIFICATION_REASON_CONTEXT
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.downloads.transfer.ActiveDownloadOperation
import com.tomasrepcik.shipwing.downloads.verification.apkVerificationExplanation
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

    override suspend fun downloadBuild(build: StoreAppBuild, cellularApproved: Boolean): AppResult<String> =
        activeDownloadOperation.start(build, cellularApproved)

    override suspend fun downloadedApkSet(
        downloadId: String,
    ): AppResult<DownloadedApkSet?> = withContext(dispatchers.io) {
        val localDownloadedApkSetResult = runSuspendAsAppResult(::mapDownloadStorageError) {
            localDownloadedApkSets.downloadedApkSet(downloadId)
        }
        if (localDownloadedApkSetResult is AppResult.Failure) return@withContext localDownloadedApkSetResult

        val localDownloadedApkSet = (localDownloadedApkSetResult as AppResult.Success).value
            ?: return@withContext AppResult.Success(null)

        val localApkFileKeysResult = localDownloadedApkSet.storedApkFileKeys()
        if (localApkFileKeysResult is AppResult.Failure) return@withContext localApkFileKeysResult

        val localApkFileKeys = (localApkFileKeysResult as AppResult.Success).value
        if (localApkFileKeys.isEmpty()) return@withContext AppResult.Success(null)

        runSuspendAsAppResult(::mapDownloadStorageError) {
            val localInstalledVersion = localStoreApps
                .storeAppPackage(localDownloadedApkSet.accountId, localDownloadedApkSet.packageName)
                ?.installedVersionCode

            localDownloadedApkSet.toDownloadedApkSet(localApkFileKeys, localInstalledVersion)
        }
    }

    override suspend fun markInstalled(downloadId: String): AppResult<Unit> = withContext(dispatchers.io) {
        val localDownloadedApkSetResult = runSuspendAsAppResult(::mapDownloadStorageError) {
            localDownloadedApkSets.downloadedApkSet(downloadId)
        }
        if (localDownloadedApkSetResult is AppResult.Failure) return@withContext localDownloadedApkSetResult

        val localDownloadedApkSet = (localDownloadedApkSetResult as AppResult.Success).value
            ?: return@withContext AppResult.Failure(
                AppError(
                    code = AppErrorCode.STORAGE,
                    diagnosticMessage = "Downloaded APK set disappeared before installation completed",
                ),
            )

        runSuspendAsAppResult(::mapDownloadStorageError) {
            localDatabase.withTransaction {
                localDownloadedApkSets.markUsed(localDownloadedApkSet.downloadId, clock.millis())
                localStoreApps.markInstalled(
                    localDownloadedApkSet.accountId,
                    localDownloadedApkSet.packageName,
                    localDownloadedApkSet.versionCode,
                )
            }
        }
    }

    override suspend fun markNotInstallable(downloadId: String, error: AppError): AppResult<Unit> =
        withContext(dispatchers.io) {
            runSuspendAsAppResult(::mapDownloadStorageError) {
                val localDownloadedApkSet = localDownloadedApkSets.downloadedApkSet(downloadId)
                    ?: return@runSuspendAsAppResult

                val buildStateExplanationToWrite = apkVerificationExplanation(
                    error.context[APK_VERIFICATION_REASON_CONTEXT],
                )

                localStoreApps.updateBuildState(
                    localDownloadedApkSet.accountId,
                    localDownloadedApkSet.packageName,
                    localDownloadedApkSet.versionCode,
                    BuildState.INCOMPATIBLE.name,
                    buildStateExplanationToWrite
                        ?: "The downloaded APK set is not safe or compatible for installation.",
                )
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
    localApkFileKeys: List<com.tomasrepcik.shipwing.platform.security.StoredApkFileKey>,
    localInstalledVersion: Long?,
) = DownloadedApkSet(
    id = downloadId,
    storeAppPackageId = StoreAppPackageId(AccountId(accountId), packageName),
    storeAppName = storeAppName,
    track = track,
    versionCode = versionCode,
    storedApkFileKeys = localApkFileKeys,
    expectedCertificateSha256 = expectedCertificateSha256,
    installedVersionCode = localInstalledVersion,
)

internal fun mapDownloadStorageError(cause: Throwable) = AppError(
    AppErrorCode.STORAGE,
    "Download persistence failed",
    cause,
)
