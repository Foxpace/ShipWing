package com.tomasrepcik.shipwing.notifications

import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.TrackType

data class StoreAppBuildNotification(
    val key: StoreAppBuildId,
    val storeAppPackageId: StoreAppPackageId,
    val storeAppName: String,
    val accountLabel: String,
    val track: String,
    val trackType: TrackType,
    val releaseName: String,
    val versionCode: Long,
)
