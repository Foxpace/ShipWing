package com.tomasrepcik.shipwing.feature.notifications.data.local

import androidx.room.Entity

@Entity(
    tableName = "published_build_notifications",
    primaryKeys = ["accountId", "packageName", "track", "versionCode"],
)
data class PublishedBuildNotificationEntity(
    val accountId: String,
    val packageName: String,
    val track: String,
    val versionCode: Long,
)
