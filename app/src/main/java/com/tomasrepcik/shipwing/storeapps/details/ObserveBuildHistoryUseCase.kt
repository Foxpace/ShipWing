package com.tomasrepcik.shipwing.storeapps.details

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.map
import com.tomasrepcik.shipwing.platform.network.NetworkPolicy
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.settings.SettingsRepository
import com.tomasrepcik.shipwing.storeapps.InstalledAppsRepository
import com.tomasrepcik.shipwing.storeapps.ReportedBuildsRepository
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppDetails
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import com.tomasrepcik.shipwing.storeapps.defaultTrack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

class ObserveBuildHistoryUseCase(
    private val apps: StoreAppRepository,
    private val installedApps: InstalledAppsRepository,
    private val reports: ReportedBuildsRepository,
    private val settings: SettingsRepository,
    private val network: NetworkPolicy,
) {
    operator fun invoke(id: StoreAppPackageId): Flow<AppResult<BuildHistory>> = flow {
        var installed = refreshInstalledVersion(id)
        var lastCode = installed?.code
        val history = apps.observeStoreAppDetails(id).combine(reportedBuilds(id)) { details, reported ->
            details.map { appDetails ->
                val code = appDetails.app?.installedVersionCode
                if (code != lastCode) {
                    lastCode = code
                    installed = if (code == null) null else refreshInstalledVersion(id)
                }
                val name = installed?.takeIf { it.code == code }?.name
                buildHistory(appDetails, reported, name)
            }
        }
        emitAll(history)
    }

    private suspend fun refreshInstalledVersion(id: StoreAppPackageId) =
        when (val result = installedApps.refreshPackage(id.packageName).recordFailure("readInstalledApps")) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> null
        }

    private fun reportedBuilds(id: StoreAppPackageId) = flow<AppResult<Set<Long>>?> {
        emit(null)
        val result = when (val options = settings.settings()) {
            is AppResult.Failure -> options
            is AppResult.Success -> {
                if (!options.value.allowCellularMetadata && network.isCellular()) return@flow
                reports.versionCodes(id).then { codes ->
                    apps.rememberEarlierBuilds(id, codes).map { codes }
                }
            }
        }
        emit(result.recordFailure("reportedBuilds"))
    }

    private fun buildHistory(
        details: StoreAppDetails,
        reported: AppResult<Set<Long>>?,
        installedVersionName: String?,
    ): BuildHistory {
        val published = details.builds.filterNot(StoreAppBuild::isManualLookup)
        val track = details.selectedTrack ?: details.latestBuild?.track ?: published.defaultTrack()
        val lane = published
            .filter { it.track == track }
            .distinctBy(StoreAppBuild::versionCode)
            .sortedByDescending(StoreAppBuild::versionCode)
        val known = details.builds.mapTo(mutableSetOf(), StoreAppBuild::versionCode)
        val listed = published.mapTo(mutableSetOf(), StoreAppBuild::versionCode)
        val withoutLane = details.builds.filter { it.isManualLookup && it.versionCode !in listed }
        return BuildHistory(
            app = details.app,
            installedVersionName = installedVersionName,
            track = track,
            tracks = published.map { it.track }.distinct().sorted(),
            latestBuild = details.latestBuild,
            builds = details.builds,
            lane = lane,
            withoutLane = withoutLane,
            canCheckEarlier = reported is AppResult.Success && known.containsAll(reported.value),
            reportingError = (reported as? AppResult.Failure)?.error,
            downloadedBuilds = details.downloadedBuilds,
        )
    }

    fun checkEarlierNumbers(
        id: StoreAppPackageId,
        range: LongRange,
        known: Set<Long>,
    ): Flow<AppResult<Long>> = flow {
        for (code in range.reversed()) {
            if (code in known) continue
            val result = rememberIfAvailable(id, code)
            emit(result.map { code })
            if (result is AppResult.Failure) return@flow
        }
    }

    private suspend fun rememberIfAvailable(id: StoreAppPackageId, code: Long): AppResult<Unit> =
        checkBuild(id, code).then { exists ->
            if (exists) apps.rememberEarlierBuilds(id, setOf(code)) else AppResult.Success(Unit)
        }

    private suspend fun checkBuild(id: StoreAppPackageId, code: Long): AppResult<Boolean> {
        if (!network.isCellular()) return reports.hasGeneratedApks(id, code)
        return settings.settings().then { options ->
            if (options.allowCellularMetadata) reports.hasGeneratedApks(id, code)
            else AppResult.Failure(
                AppError(
                    AppErrorCode.NETWORK,
                    "Metadata refresh is disabled on cellular networks",
                    context = mapOf("cellularBlocked" to "true"),
                ),
            )
        }
    }
}
