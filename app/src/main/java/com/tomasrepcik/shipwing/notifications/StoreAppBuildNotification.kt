package com.tomasrepcik.shipwing.notifications

import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.StoreAppDetails

data class StoreAppBuildNotification(
    val key: StoreAppBuildId,
    val storeAppName: String,
    val accountLabel: String,
    val releaseName: String,
) {
    val track get() = key.track
    val versionCode get() = key.versionCode
    val storeAppPackageId get() = key.storeAppPackageId
}

internal fun StoreAppDetails.notificationFor(key: StoreAppBuildId): StoreAppBuildNotification? {
    val installed = app?.installedVersionCode ?: return null
    if (key.versionCode <= installed || key.track != latestBuild?.track) return null
    return builds.firstOrNull { it.id == key && !it.isManualLookup && !it.isUnlisted }?.let { build ->
        StoreAppBuildNotification(key, build.storeAppName, build.accountLabel, build.releaseName)
    }
}
