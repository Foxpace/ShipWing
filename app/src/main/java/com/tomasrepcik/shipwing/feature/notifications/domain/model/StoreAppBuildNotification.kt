package com.tomasrepcik.shipwing.feature.notifications.domain.model

import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppBuildId
import com.tomasrepcik.shipwing.core.model.TrackType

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
