package com.tomasrepcik.shipwing.feature.applications.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppBuildApkUpdate
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppBuildEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppDao
import com.tomasrepcik.shipwing.feature.applications.data.local.encodeApkDownloadUrls
import com.tomasrepcik.shipwing.feature.applications.data.local.toDomain
import com.tomasrepcik.shipwing.feature.applications.data.remote.DownloadableApkSet
import com.tomasrepcik.shipwing.feature.applications.data.remote.DownloadableApkSetSelector
import com.tomasrepcik.shipwing.feature.applications.data.remote.DownloadableApkSetUnavailableReason
import com.tomasrepcik.shipwing.feature.applications.data.remote.StoreAppRemoteDataSource
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetDao
import java.time.Clock

internal class StoreAppBuildLookup(
    private val localStoreApps: StoreAppDao,
    private val localAccounts: AccountDao,
    private val localDownloadedApkSets: DownloadedApkSetDao,
    private val remoteStoreAppSource: StoreAppRemoteDataSource,
    private val localInstalledPackages: InstalledPackageProvider,
    private val clock: Clock,
) {
    suspend fun lookup(storeAppPackageId: StoreAppPackageId, versionCode: Long): AppResult<StoreAppBuild?> {
        val localBuildResult = loadLocalBuild(storeAppPackageId, versionCode)
        if (
            localBuildResult is AppResult.Failure ||
            (localBuildResult is AppResult.Success && localBuildResult.value != null)
        ) {
            return localBuildResult
        }

        return lookupRemote(storeAppPackageId, versionCode)
    }

    suspend fun resolveDownloadableApkSet(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
    ): AppResult<StoreAppBuild> =
        when (
            val remoteDownloadableApkSetResult = remoteStoreAppSource.fetchDownloadableApkSet(
                storeAppPackageId.accountId,
                storeAppPackageId.packageName,
                versionCode,
            )
        ) {
            is AppResult.Success -> when (
                val localWriteResult = persistResolvedApkSet(
                    storeAppPackageId,
                    versionCode,
                    remoteDownloadableApkSetResult.value,
                )
            ) {
                is AppResult.Success -> AppResult.Success(inferLocalBuildState(localWriteResult.value))
                is AppResult.Failure -> localWriteResult
            }
            is AppResult.Failure -> persistApkSetFailure(
                storeAppPackageId,
                versionCode,
                remoteDownloadableApkSetResult,
            )
        }

    private suspend fun loadLocalBuild(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
    ): AppResult<StoreAppBuild?> =
        runSuspendAsAppResult(::mapStoreAppStorageError) {
            val localStoreAppBuild = localStoreApps.storeAppBuild(
                storeAppPackageId.accountId.value,
                storeAppPackageId.packageName,
                versionCode,
            )
            val localAccount = localAccounts.account(storeAppPackageId.accountId.value)
            val localStoreAppPackage = localStoreApps.storeAppPackage(
                storeAppPackageId.accountId.value,
                storeAppPackageId.packageName,
            )

            localStoreAppBuild?.toDomain(
                localAccount?.label.orEmpty(),
                localStoreAppPackage?.storeAppName ?: storeAppPackageId.packageName,
            )?.copy(
                buildState = inferObservedBuildState(
                    storedState = BuildState.valueOf(localStoreAppBuild.buildState),
                    versionCode = localStoreAppBuild.versionCode,
                    installedVersionCode = localStoreAppPackage?.installedVersionCode,
                    hasDownloadedApkSet = localDownloadedApkSets.hasDownloadedApkSet(
                        storeAppPackageId.accountId.value,
                        storeAppPackageId.packageName,
                        versionCode,
                    ),
                ),
            )
        }

    private suspend fun lookupRemote(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
    ): AppResult<StoreAppBuild?> =
        when (
            val remoteDownloadableApkSetResult = remoteStoreAppSource.fetchDownloadableApkSet(
                storeAppPackageId.accountId,
                storeAppPackageId.packageName,
                versionCode,
            )
        ) {
            is AppResult.Success -> when (
                val localWriteResult = persistManualLookup(
                    storeAppPackageId,
                    versionCode,
                    remoteDownloadableApkSetResult.value,
                )
            ) {
                is AppResult.Success -> AppResult.Success(
                    localWriteResult.value?.let { writtenBuild -> inferLocalBuildState(writtenBuild) },
                )
                is AppResult.Failure -> localWriteResult
            }
            is AppResult.Failure -> if (remoteDownloadableApkSetResult.error.code == AppErrorCode.NOT_FOUND) {
                AppResult.Success(null)
            } else {
                remoteDownloadableApkSetResult
            }
        }

    private suspend fun persistResolvedApkSet(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
        remoteDownloadableApkSet: DownloadableApkSet,
    ): AppResult<StoreAppBuild> {
        val localStoreAppBuildWriteResult = runSuspendAsAppResult(::mapStoreAppStorageError) {
            val apkSetUpdateToWrite = StoreAppBuildApkUpdate(
                accountId = storeAppPackageId.accountId.value,
                packageName = storeAppPackageId.packageName,
                versionCode = versionCode,
                apkDownloadUrlsJson = encodeApkDownloadUrls(remoteDownloadableApkSet.downloadUrls),
                buildState = BuildState.AVAILABLE.name,
                stateExplanation = null,
                expectedCertificateSha256 = remoteDownloadableApkSet.certificateSha256Hash,
            )
            localStoreApps.updateStoreAppBuildApk(apkSetUpdateToWrite)
            localStoreApps.storeAppBuild(
                storeAppPackageId.accountId.value,
                storeAppPackageId.packageName,
                versionCode,
            )
        }
        if (localStoreAppBuildWriteResult is AppResult.Failure) return localStoreAppBuildWriteResult

        val localWrittenStoreAppBuild = (localStoreAppBuildWriteResult as AppResult.Success).value
        if (localWrittenStoreAppBuild == null) {
            return createStoreAppStorageFailure("Resolved store app build disappeared before persistence")
        }

        return runSuspendAsAppResult(::mapStoreAppStorageError) {
            localWrittenStoreAppBuild.toDomain(
                localAccounts.account(storeAppPackageId.accountId.value)?.label.orEmpty(),
                localStoreApps.storeAppPackage(
                    storeAppPackageId.accountId.value,
                    storeAppPackageId.packageName,
                )?.storeAppName ?: storeAppPackageId.packageName,
            )
        }
    }

    private suspend fun persistApkSetFailure(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
        failure: AppResult.Failure,
    ): AppResult<StoreAppBuild> {
        val unavailableApkSetReason = failure.error
            .context[DownloadableApkSetSelector.APK_SET_UNAVAILABLE_REASON_CONTEXT]
            ?.let { unavailableReasonName ->
                DownloadableApkSetUnavailableReason.entries.firstOrNull { reason ->
                    reason.name == unavailableReasonName
                }
            }

        val buildStateToWrite = when (unavailableApkSetReason?.errorCode) {
            AppErrorCode.NOT_FOUND -> BuildState.UNAVAILABLE
            AppErrorCode.VALIDATION -> BuildState.INCOMPATIBLE
            null,
            AppErrorCode.NETWORK,
            AppErrorCode.TIMEOUT,
            AppErrorCode.UNAUTHORIZED,
            AppErrorCode.FORBIDDEN,
            AppErrorCode.CONFLICT,
            AppErrorCode.STORAGE,
            AppErrorCode.UNKNOWN,
            -> BuildState.FAILED
        }

        val unavailableApkSetUpdateToWrite = StoreAppBuildApkUpdate(
            accountId = storeAppPackageId.accountId.value,
            packageName = storeAppPackageId.packageName,
            versionCode = versionCode,
            apkDownloadUrlsJson = null,
            buildState = buildStateToWrite.name,
            stateExplanation = unavailableApkSetReason?.explanation ?: "APK lookup failed. Try again.",
            expectedCertificateSha256 = null,
        )
        val localWriteResult = runSuspendAsAppResult(::mapStoreAppStorageError) {
            localStoreApps.updateStoreAppBuildApk(unavailableApkSetUpdateToWrite)
        }

        return if (localWriteResult is AppResult.Failure) localWriteResult else failure
    }

    private suspend fun persistManualLookup(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
        remoteDownloadableApkSet: DownloadableApkSet,
    ): AppResult<StoreAppBuild?> {
        val localStoreAppPackageResult = runSuspendAsAppResult(::mapStoreAppStorageError) {
            localStoreApps.storeAppPackage(storeAppPackageId.accountId.value, storeAppPackageId.packageName)
        }
        if (localStoreAppPackageResult is AppResult.Failure) return localStoreAppPackageResult

        val localStoreAppPackage = (localStoreAppPackageResult as AppResult.Success).value
        if (localStoreAppPackage == null) {
            return createStoreAppStorageFailure("Store app package must be saved before version lookup")
        }

        return runSuspendAsAppResult(::mapStoreAppStorageError) {
            val storeAppBuildToWrite = StoreAppBuildEntity(
                accountId = storeAppPackageId.accountId.value,
                packageName = storeAppPackageId.packageName,
                track = MANUAL_TRACK,
                trackType = TrackType.CLOSED.name,
                releaseName = "Version $versionCode",
                versionCode = versionCode,
                lifecycleStatus = "available",
                buildState = inferBuildState(
                    versionCode,
                    localInstalledPackages.versionCode(storeAppPackageId.packageName),
                ).name,
                stateExplanation = null,
                releaseNotes = "",
                downloadSizeBytes = null,
                apkDownloadUrlsJson = encodeApkDownloadUrls(remoteDownloadableApkSet.downloadUrls),
                discoveredAtEpochMillis = clock.millis(),
                expectedCertificateSha256 = remoteDownloadableApkSet.certificateSha256Hash,
            )

            localStoreApps.upsertStoreAppBuilds(listOf(storeAppBuildToWrite))

            storeAppBuildToWrite.toDomain(
                localAccounts.account(storeAppPackageId.accountId.value)?.label.orEmpty(),
                localStoreAppPackage.storeAppName,
            )
        }
    }

    private suspend fun inferLocalBuildState(writtenBuild: StoreAppBuild): StoreAppBuild {
        val localStoreAppPackage = localStoreApps.storeAppPackage(
            writtenBuild.storeAppPackageId.accountId.value,
            writtenBuild.storeAppPackageId.packageName,
        )
        val localHasDownloadedApkSet = localDownloadedApkSets.hasDownloadedApkSet(
            writtenBuild.storeAppPackageId.accountId.value,
            writtenBuild.storeAppPackageId.packageName,
            writtenBuild.versionCode,
        )

        return writtenBuild.copy(
            buildState = inferObservedBuildState(
                storedState = writtenBuild.buildState,
                versionCode = writtenBuild.versionCode,
                installedVersionCode = localStoreAppPackage?.installedVersionCode,
                hasDownloadedApkSet = localHasDownloadedApkSet,
            ),
        )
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

private const val MANUAL_TRACK = "manual"
