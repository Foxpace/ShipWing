package com.tomasrepcik.shipwing.feature.notifications.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.feature.notifications.domain.model.NewBuildNotification

interface NewBuildNotificationSource {
    suspend fun notification(key: ReleaseKey): AppResult<NewBuildNotification?>
}

interface NewBuildNotificationLedger {
    suspend fun wasHandled(key: ReleaseKey): AppResult<Boolean>
    suspend fun markHandled(key: ReleaseKey): AppResult<Unit>
}

interface NewBuildNotificationPublisher {
    fun createChannel(): AppResult<Unit>
    fun publish(notification: NewBuildNotification): AppResult<Unit>
}
