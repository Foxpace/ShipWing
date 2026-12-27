package com.tomasrepcik.shipwing.notifications

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId

interface BuildNotificationDeliveryRepository {
    suspend fun pending(accountId: AccountId): AppResult<List<StoreAppBuildId>>
    suspend fun markHandled(key: StoreAppBuildId): AppResult<Unit>
}

interface StoreAppBuildNotificationPublisher {
    fun createChannel(): AppResult<Unit>
    fun publish(notification: StoreAppBuildNotification): AppResult<Unit>
}
