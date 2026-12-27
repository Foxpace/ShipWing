package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.accounts.storage.AccountDao
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.storeapps.googleplay.DownloadableApkSet
import com.tomasrepcik.shipwing.storeapps.googleplay.DownloadableApkSetSelector
import com.tomasrepcik.shipwing.storeapps.googleplay.DownloadableApkSetUnavailableReason
import com.tomasrepcik.shipwing.storeapps.googleplay.StoreAppRemoteDataSource
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppBuildApkUpdate
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppBuildEntity
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppDao
import com.tomasrepcik.shipwing.storeapps.storage.encodeApkDownloadUrls
import com.tomasrepcik.shipwing.storeapps.storage.toDomain
import java.time.Clock

internal class StoreAppBuildLookup(
    private val localStoreApps: StoreAppDao,
    private val localAccounts: AccountDao,
    private val remoteStoreAppSource: StoreAppRemoteDataSource,
    private val clock: Clock,
) {
    suspend fun resolveDownloadableApkSet(build: StoreAppBuild): AppResult<StoreAppBuild> {
        val remoteApkSetResult = remoteStoreAppSource.fetchDownloadableApkSet(
            build.storeAppPackageId.accountId,
            build.storeAppPackageId.packageName,
            build.versionCode,
            build.trackType,
        )
        if (remoteApkSetResult is AppResult.Failure) {
            return persistApkSetFailure(build.id, remoteApkSetResult)
        }

        val remoteApkSet = (remoteApkSetResult as AppResult.Success).value
        return persistResolvedApkSet(build.id, remoteApkSet)
    }

    suspend fun lookupRemote(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
    ): AppResult<StoreAppBuild?> {
        val remoteApkSetResult = remoteStoreAppSource.fetchDownloadableApkSet(
            storeAppPackageId.accountId,
            storeAppPackageId.packageName,
            versionCode,
            TrackType.CLOSED,
        )
        if (remoteApkSetResult is AppResult.Failure) {
            return if (remoteApkSetResult.error.code == AppErrorCode.NOT_FOUND) {
                AppResult.Success(null)
            } else {
                remoteApkSetResult
            }
        }

        val remoteApkSet = (remoteApkSetResult as AppResult.Success).value
        return persistManualLookup(storeAppPackageId, versionCode, remoteApkSet)
    }

    private suspend fun persistResolvedApkSet(
        id: StoreAppBuildId,
        remoteDownloadableApkSet: DownloadableApkSet,
    ): AppResult<StoreAppBuild> {
        val localStoreAppBuildWriteResult = runSuspendAsAppResult(::mapStoreAppStorageError) {
            val apkSetUpdateToWrite = StoreAppBuildApkUpdate(
                accountId = id.accountId.value,
                packageName = id.packageName,
                track = id.track,
                versionCode = id.versionCode,
                apkDownloadUrlsJson = encodeApkDownloadUrls(remoteDownloadableApkSet.downloadUrls),
                apkAvailability = ApkAvailability.AVAILABLE,
                stateExplanation = null,
                expectedCertificateSha256 = remoteDownloadableApkSet.certificateSha256Hash,
            )
            localStoreApps.updateStoreAppBuildApk(apkSetUpdateToWrite)
        }
        if (localStoreAppBuildWriteResult is AppResult.Failure) return localStoreAppBuildWriteResult

        val localWrittenStoreAppBuild = (localStoreAppBuildWriteResult as AppResult.Success).value
        if (localWrittenStoreAppBuild == null) {
            return createStoreAppStorageFailure("Resolved store app build disappeared before persistence")
        }

        return runSuspendAsAppResult(::mapStoreAppStorageError) {
            localWrittenStoreAppBuild.toDomain(
                localAccounts.account(id.accountId.value)?.label.orEmpty(),
                localStoreApps.storeAppPackage(
                    id.accountId.value,
                    id.packageName,
                )?.storeAppName ?: id.packageName,
            )
        }
    }

    private suspend fun persistApkSetFailure(
        id: StoreAppBuildId,
        failure: AppResult.Failure,
    ): AppResult<StoreAppBuild> {
        val reason = failure.error.context[DownloadableApkSetSelector.APK_SET_UNAVAILABLE_REASON_CONTEXT]
        val unavailable = DownloadableApkSetUnavailableReason.entries.find { it.name == reason }
        val availability = when {
            failure.error.code == AppErrorCode.NOT_FOUND -> ApkAvailability.UNAVAILABLE
            unavailable != null -> ApkAvailability.INCOMPATIBLE
            else -> ApkAvailability.FAILED
        }

        val unavailableApkSetUpdateToWrite = StoreAppBuildApkUpdate(
            accountId = id.accountId.value,
            packageName = id.packageName,
            track = id.track,
            versionCode = id.versionCode,
            apkDownloadUrlsJson = null,
            apkAvailability = availability,
            stateExplanation = unavailable?.name,
            expectedCertificateSha256 = null,
        )
        val localWriteResult = runSuspendAsAppResult(::mapStoreAppStorageError) {
            localStoreApps.updateStoreAppBuildApk(unavailableApkSetUpdateToWrite)
        }

        return if (localWriteResult is AppResult.Failure) localWriteResult else failure
    }

    suspend fun rememberEarlierBuilds(id: StoreAppPackageId, versionCodes: Set<Long>): AppResult<Unit> =
        runSuspendAsAppResult(::mapStoreAppStorageError) {
            val builds = versionCodes.filter { it > 0 }.map { buildWithoutLane(id, it) }
            if (builds.isNotEmpty()) localStoreApps.rememberEarlierBuilds(id.accountId.value, id.packageName, builds)
        }

    private fun buildWithoutLane(id: StoreAppPackageId, versionCode: Long) = StoreAppBuildEntity(
        accountId = id.accountId.value,
        packageName = id.packageName,
        track = MANUAL_TRACK,
        trackType = TrackType.CLOSED.name,
        releaseName = "",
        versionCode = versionCode,
        lifecycleStatus = "available",
        apkAvailability = ApkAvailability.AVAILABLE,
        stateExplanation = null,
        downloadSizeBytes = null,
        apkDownloadUrlsJson = null,
        discoveredAtEpochMillis = clock.millis(),
        expectedCertificateSha256 = null,
    )

    private suspend fun persistManualLookup(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
        remoteDownloadableApkSet: DownloadableApkSet,
    ): AppResult<StoreAppBuild> {
        val localStoreAppPackageResult = runSuspendAsAppResult(::mapStoreAppStorageError) {
            localStoreApps.storeAppPackage(storeAppPackageId.accountId.value, storeAppPackageId.packageName)
        }
        if (localStoreAppPackageResult is AppResult.Failure) return localStoreAppPackageResult

        val localStoreAppPackage = (localStoreAppPackageResult as AppResult.Success).value
        if (localStoreAppPackage == null) {
            return createStoreAppStorageFailure("Store app package must be saved before version lookup")
        }

        return runSuspendAsAppResult(::mapStoreAppStorageError) {
            val storeAppBuildToWrite = buildWithoutLane(storeAppPackageId, versionCode).copy(
                apkDownloadUrlsJson = encodeApkDownloadUrls(remoteDownloadableApkSet.downloadUrls),
                expectedCertificateSha256 = remoteDownloadableApkSet.certificateSha256Hash,
            )

            localStoreApps.upsertStoreAppBuilds(listOf(storeAppBuildToWrite))

            storeAppBuildToWrite.toDomain(
                localAccounts.account(storeAppPackageId.accountId.value)?.label.orEmpty(),
                localStoreAppPackage.storeAppName,
            )
        }
    }
}

private fun createStoreAppStorageFailure(message: String): AppResult.Failure = AppResult.Failure(
    AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = message,
    ),
)

internal fun mapStoreAppStorageError(throwable: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Store app storage operation failed",
    cause = throwable,
)

internal const val MANUAL_TRACK = "manual"
