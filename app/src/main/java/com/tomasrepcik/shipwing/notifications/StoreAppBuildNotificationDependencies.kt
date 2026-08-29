package com.tomasrepcik.shipwing.notifications

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.notifications.StoreAppBuildNotification

interface StoreAppBuildNotificationSource {
    suspend fun notification(key: StoreAppBuildId): AppResult<StoreAppBuildNotification?>
}

interface PublishedBuildNotificationRepository {
    suspend fun wasHandled(key: StoreAppBuildId): AppResult<Boolean>
    suspend fun markHandled(key: StoreAppBuildId): AppResult<Unit>
}

interface StoreAppBuildNotificationPublisher {
    fun createChannel(): AppResult<Unit>
    fun publish(notification: StoreAppBuildNotification): AppResult<Unit>
}
