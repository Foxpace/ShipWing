package com.tomasrepcik.shipwing.storeapps.details

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage

data class BuildHistory(
    val app: StoreAppPackage? = null,
    val installedVersionName: String? = null,
    val track: String? = null,
    val tracks: List<String> = emptyList(),
    val latestBuild: StoreAppBuild? = null,
    val builds: List<StoreAppBuild> = emptyList(),
    val lane: List<StoreAppBuild> = emptyList(),
    val withoutLane: List<StoreAppBuild> = emptyList(),
    val canCheckEarlier: Boolean = false,
    val reportingError: AppError? = null,
    val downloadedBuilds: Set<StoreAppBuildId> = emptySet(),
) {
    val knownVersionCodes: Set<Long> by lazy {
        builds.mapTo(mutableSetOf(), StoreAppBuild::versionCode)
    }

    private val numberRanges by lazy { BuildNumberRanges(builds) }

    val unconfirmedBuildsForLane: List<StoreAppBuild> by lazy {
        withoutLane.filter { build ->
            val possible = numberRanges.possibleTracks(build.versionCode)
            possible.isEmpty() || track == null || track in possible
        }
    }

    fun likelyTrack(build: StoreAppBuild): String? =
        if (build.isManualLookup) numberRanges.possibleTracks(build.versionCode).singleOrNull() else null

    private val savedBeforeLaneWasKnown by lazy {
        builds.filter { it.isManualLookup && it.id in downloadedBuilds }
            .associateBy(StoreAppBuild::versionCode, StoreAppBuild::id)
    }

    fun previousDownload(build: StoreAppBuild): StoreAppBuildId? =
        if (build.isManualLookup) null else savedBeforeLaneWasKnown[build.versionCode]

    fun updatedBuild(found: StoreAppBuild): StoreAppBuild {
        if (found.isManualLookup) {
            lane.find { it.versionCode == found.versionCode }?.let { return it }
            builds.find { !it.isManualLookup && it.versionCode == found.versionCode }?.let { return it }
        }
        return builds.find { it.id == found.id } ?: found
    }

    fun hasNoEarlierLookups(code: Long): Boolean =
        unconfirmedBuildsForLane.none { it.versionCode < code }
}
