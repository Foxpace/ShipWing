package com.tomasrepcik.shipwing.feature.applications.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppPackage
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppPackageEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppDao
import com.tomasrepcik.shipwing.feature.applications.data.local.toDomain
import com.tomasrepcik.shipwing.feature.applications.domain.repository.StoreAppRepository
import com.tomasrepcik.shipwing.feature.applications.domain.repository.AccountStoreAppRefresh
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

internal class OfflineFirstStoreAppRepository(
    private val localStoreApps: StoreAppDao,
    private val localAccounts: AccountDao,
    private val localDownloadedApkSets: DownloadedApkSetDao,
    private val dispatchers: DispatchersProvider,
    private val refreshOperation: StoreAppRefreshOperation,
    private val versionLookup: StoreAppBuildLookup,
) : StoreAppRepository {
    override fun observeStoreAppPackages(): Flow<AppResult<List<StoreAppPackage>>> = combine(
        localStoreApps.observeStoreAppPackages(),
        localAccounts.observeAll(),
    ) { localStoreAppPackages, localAccountEntities ->
        val localAccountLabelsById = localAccountEntities.associate { localAccount ->
            localAccount.id to localAccount.label
        }

        val domainApplications: AppResult<List<StoreAppPackage>> = AppResult.Success(
            localStoreAppPackages.map { localStoreAppPackage ->
                localStoreAppPackage.toDomain(localAccountLabelsById[localStoreAppPackage.accountId].orEmpty())
            },
        )
        domainApplications
    }.catch { throwable -> emitStorageFailure(throwable, "Unable to observe applications") }

    override fun observeStoreAppBuilds(
        storeAppPackageId: StoreAppPackageId,
    ): Flow<AppResult<List<StoreAppBuild>>> = combine(
        localStoreApps.observeStoreAppBuilds(storeAppPackageId.accountId.value, storeAppPackageId.packageName),
        localStoreApps.observeStoreAppPackage(storeAppPackageId.accountId.value, storeAppPackageId.packageName),
        localAccounts.observeAll(),
        localDownloadedApkSets.observeDownloadedVersionCodes(
            storeAppPackageId.accountId.value,
            storeAppPackageId.packageName,
        ),
    ) { localStoreAppBuilds, localStoreAppPackage, localAccountEntities, localDownloadedVersionCodes ->
        val localAccountLabel = localAccountEntities
            .firstOrNull { localAccount -> localAccount.id == storeAppPackageId.accountId.value }
            ?.label
            .orEmpty()
        val localDownloadedVersions = localDownloadedVersionCodes.toSet()

        val domainBuilds = localStoreAppBuilds.map { localStoreAppBuild ->
            localStoreAppBuild.toDomain(
                localAccountLabel,
                localStoreAppPackage?.storeAppName ?: storeAppPackageId.packageName,
            ).copy(
                buildState = inferObservedBuildState(
                    storedState = BuildState.valueOf(localStoreAppBuild.buildState),
                    versionCode = localStoreAppBuild.versionCode,
                    installedVersionCode = localStoreAppPackage?.installedVersionCode,
                    hasDownloadedApkSet = localStoreAppBuild.versionCode in localDownloadedVersions,
                ),
            )
        }

        val domainBuildResult: AppResult<List<StoreAppBuild>> = AppResult.Success(domainBuilds)

        domainBuildResult
    }.catch { throwable -> emitStorageFailure(throwable, "Unable to observe releases") }

    override suspend fun refresh(accountId: AccountId): AppResult<AccountStoreAppRefresh> =
        withContext(dispatchers.io) {
            refreshOperation.refresh(accountId)
        }

    override suspend fun addStoreAppPackage(accountId: AccountId, packageName: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            val normalizedPackageName = packageName.trim()
            if (!PACKAGE_PATTERN.matches(normalizedPackageName)) {
                return@withContext AppResult.Failure(
                    AppError(AppErrorCode.VALIDATION, "Manual package name is invalid"),
                )
            }

            runSuspendAsAppResult(::mapStoreAppStorageError) {
                val storeAppPackageToWrite = normalizedPackageName.toManualEntity(accountId)
                localStoreApps.upsertStoreAppPackages(listOf(storeAppPackageToWrite))
            }
        }

    override suspend fun lookupStoreAppBuild(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
    ): AppResult<StoreAppBuild?> =
        withContext(dispatchers.io) { versionLookup.lookup(storeAppPackageId, versionCode) }

    override suspend fun resolveDownloadableApkSet(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
    ): AppResult<StoreAppBuild> = withContext(dispatchers.io) {
        versionLookup.resolveDownloadableApkSet(storeAppPackageId, versionCode)
    }

    override suspend fun toggleFavorite(storeAppPackageId: StoreAppPackageId): AppResult<Unit> =
        withContext(dispatchers.io) {
            runSuspendAsAppResult(::mapStoreAppStorageError) {
                localStoreApps.toggleFavorite(storeAppPackageId.accountId.value, storeAppPackageId.packageName)
            }
        }

    private fun String.toManualEntity(accountId: AccountId) = StoreAppPackageEntity(
        accountId = accountId.value,
        packageName = this,
        storeAppName = this,
        isFavorite = false,
        installedVersionCode = null,
        latestVersionCode = null,
        lastUpdatedAtEpochMillis = null,
        hasNotificationBaseline = false,
    )

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<AppResult<T>>.emitStorageFailure(
        throwable: Throwable,
        message: String,
    ) {
        if (throwable is CancellationException) throw throwable

        emit(AppResult.Failure(AppError(AppErrorCode.STORAGE, message, throwable)))
    }

    companion object {
        private val PACKAGE_PATTERN = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")
    }
}

internal fun inferObservedBuildState(
    storedState: BuildState,
    versionCode: Long,
    installedVersionCode: Long?,
    hasDownloadedApkSet: Boolean,
): BuildState = when {
    storedState in setOf(BuildState.INCOMPATIBLE, BuildState.UNAVAILABLE, BuildState.FAILED) -> storedState
    versionCode == installedVersionCode -> BuildState.INSTALLED
    hasDownloadedApkSet -> BuildState.DOWNLOADED
    else -> inferBuildState(versionCode, installedVersionCode)
}
