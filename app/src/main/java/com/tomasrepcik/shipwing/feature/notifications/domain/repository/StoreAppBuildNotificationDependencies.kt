package com.tomasrepcik.shipwing.feature.notifications.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.StoreAppBuildId
import com.tomasrepcik.shipwing.feature.notifications.domain.model.StoreAppBuildNotification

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
