package com.tomasrepcik.shipwing.storeapps.googleplay

import com.tomasrepcik.shipwing.storeapps.TrackType

data class RemoteStoreApps(
    val storeAppPackages: List<RemoteStoreAppPackage>,
    val storeAppBuilds: List<RemoteStoreAppBuild>,
)

data class RemoteStoreAppPackage(
    val packageName: String,
    val displayName: String,
)

data class RemoteStoreAppBuild(
    val packageName: String,
    val track: String,
    val trackType: TrackType,
    val releaseName: String,
    val versionCode: Long,
    val lifecycleStatus: String,
    val releaseNotes: String,
)
