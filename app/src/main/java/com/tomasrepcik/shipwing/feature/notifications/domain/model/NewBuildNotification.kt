package com.tomasrepcik.shipwing.feature.notifications.domain.model

import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.core.model.TrackType

data class NewBuildNotification(
    val key: ReleaseKey,
    val identity: AppIdentity,
    val applicationName: String,
    val accountLabel: String,
    val track: String,
    val trackType: TrackType,
    val releaseName: String,
    val versionCode: Long,
)
