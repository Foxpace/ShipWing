package com.tomasrepcik.shipwing.notifications.storage

import androidx.room.Entity

@Entity(
    tableName = "build_notification_deliveries",
    primaryKeys = ["accountId", "packageName", "track", "versionCode"],
)
data class BuildNotificationDeliveryEntity(
    val accountId: String,
    val packageName: String,
    val track: String,
    val versionCode: Long,
    val pending: Boolean = true,
)
