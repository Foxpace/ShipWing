package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.accounts.storage.AccountEntity
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.map
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.settings.SettingsRepository
import com.tomasrepcik.shipwing.storeapps.refresh.AccountStoreAppRefresh
import com.tomasrepcik.shipwing.storeapps.refresh.StoreAppRefreshOperation
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppBuildEntity
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppPackageEntity
import com.tomasrepcik.shipwing.storeapps.storage.toDomain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal class OfflineFirstStoreAppRepository(
    database: ShipWingDatabase,
    private val dispatchers: DispatchersProvider,
    private val refreshOperation: StoreAppRefreshOperation,
    private val versionLookup: StoreAppBuildLookup,
    private val settingsRepository: SettingsRepository,
) : StoreAppRepository {
    private val localStoreApps = database.storeAppDao()
    private val localAccounts = database.accountDao()
    private val localDownloadedApkSets = database.downloadedApkSetDao()

    override fun observeStoreAppPackages(): Flow<AppResult<List<StoreAppPackage>>> = combine(
        localStoreApps.observeStoreAppPackages(),
        localAccounts.observeAll(),
        localStoreApps.observeAllBuilds(),
        settingsRepository.observeSelectedTracks(),
    ) { localStoreAppPackages, localAccountEntities, allBuilds, selectedTracksResult ->
        selectedTracksResult.map { selectedTracks ->
            mapStoreAppPackages(
                localStoreAppPackages = localStoreAppPackages,
                localAccountEntities = localAccountEntities,
                allBuilds = allBuilds,
                selectedTracks = selectedTracks,
            )
        }
    }.catch { throwable -> emitStorageFailure(throwable, "Unable to observe store app packages") }

    override fun observeStoreAppDetails(id: StoreAppPackageId): Flow<AppResult<StoreAppDetails>> = combine(
        localStoreApps.observeStoreAppBuilds(id.accountId.value, id.packageName),
        localStoreApps.observeStoreAppPackage(id.accountId.value, id.packageName),
        localAccounts.observeLabel(id.accountId.value),
        localDownloadedApkSets.observeDownloadedBuilds(id.accountId.value, id.packageName),
        settingsRepository.observeSelectedTracks(),
    ) { localBuilds, localPackage, label, localDownloads, tracks ->
        tracks.map { selected ->
            val app = localPackage?.toDomain(label.orEmpty())
            val savedBuilds = localDownloads.mapTo(mutableSetOf()) {
                StoreAppBuildId(id.accountId, id.packageName, it.track, it.versionCode)
            }
            val builds = localBuilds.map { entity ->
                val build = entity.toDomain(label.orEmpty(), app?.displayName ?: id.packageName)
                build.copy(
                    buildState = inferObservedBuildState(
                        build.buildState,
                        build.versionCode,
                        app?.installedVersionCode,
                        build.id in savedBuilds,
                    ),
                )
            }
            StoreAppDetails(app, builds, selected[id], savedBuilds)
        }
    }.catch { throwable -> emitStorageFailure(throwable, "Unable to observe app details") }

    override suspend fun refresh(accountId: AccountId): AppResult<AccountStoreAppRefresh> =
        withContext(dispatchers.io) {
            refreshOperation.refresh(accountId)
        }

    override suspend fun rememberEarlierBuilds(id: StoreAppPackageId, versionCodes: Set<Long>): AppResult<Unit> =
        withContext(dispatchers.io) { versionLookup.rememberEarlierBuilds(id, versionCodes) }

    override suspend fun lookupStoreAppBuild(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
    ): AppResult<StoreAppBuild?> =
        withContext(dispatchers.io) {
            observeStoreAppDetails(storeAppPackageId).first().then { details ->
                val saved = details.buildForVersion(versionCode)
                if (saved != null) AppResult.Success(saved)
                else versionLookup.lookupRemote(storeAppPackageId, versionCode)
            }
        }

    override suspend fun resolveDownloadableApkSet(build: StoreAppBuild): AppResult<StoreAppBuild> =
        withContext(dispatchers.io) { versionLookup.resolveDownloadableApkSet(build) }

    private fun mapStoreAppPackages(
        localStoreAppPackages: List<StoreAppPackageEntity>,
        localAccountEntities: List<AccountEntity>,
        allBuilds: List<StoreAppBuildEntity>,
        selectedTracks: Map<StoreAppPackageId, String>,
    ): List<StoreAppPackage> {
        val accountLabelsById = localAccountEntities.associate { account -> account.id to account.label }

        val buildsByPackage = allBuilds.groupBy { it.accountId to it.packageName }
        return localStoreAppPackages.map { localStoreAppPackage ->
            val accountLabel = accountLabelsById[localStoreAppPackage.accountId].orEmpty()
            val storeAppPackage = localStoreAppPackage.toDomain(accountLabel)
            val key = localStoreAppPackage.accountId to localStoreAppPackage.packageName
            val storeAppBuilds = buildsByPackage[key].orEmpty()
                .map { build -> build.toDomain(storeAppPackage.accountLabel, storeAppPackage.displayName) }
            val selectedTrack = selectedTracks[storeAppPackage.storeAppPackageId]
            val latestBuild = latestBuildForTrack(storeAppBuilds, selectedTrack)

            storeAppPackage.copy(
                latestBuild = latestBuild,
                latestVersionCode = latestBuild?.versionCode,
            )
        }
    }

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<AppResult<T>>.emitStorageFailure(
        throwable: Throwable,
        message: String,
    ) {
        if (throwable is CancellationException) throw throwable

        emit(AppResult.Failure(AppError(AppErrorCode.STORAGE, message, throwable)))
    }

}
