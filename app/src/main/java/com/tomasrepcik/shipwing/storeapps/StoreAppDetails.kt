package com.tomasrepcik.shipwing.storeapps

data class StoreAppDetails(
    val app: StoreAppPackage?,
    val builds: List<StoreAppBuild>,
    val selectedTrack: String?,
    val downloadedBuilds: Set<StoreAppBuildId>,
) {
    val latestBuild = latestBuildForTrack(builds, selectedTrack)

    fun buildForVersion(versionCode: Long): StoreAppBuild? {
        val preferred = selectedTrack ?: latestBuild?.track
        return builds.filter { it.versionCode == versionCode }.minWithOrNull(
            compareBy<StoreAppBuild> { it.isManualLookup }
                .thenBy { it.track != preferred }
                .thenBy { it.trackType != TrackType.PRODUCTION }
                .thenBy { it.track },
        )
    }
}
