package com.tomasrepcik.shipwing.notifications.storage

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
