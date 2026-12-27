package com.tomasrepcik.shipwing.notifications

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.StoreAppDetails
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NotifyAboutStoreAppBuildsUseCase(
    private val storeApps: StoreAppRepository,
    private val notificationLedger: BuildNotificationDeliveryRepository,
    private val notificationPublisher: StoreAppBuildNotificationPublisher,
) {
    // Concurrent manual and background refreshes must not both publish before Room acknowledges a build.
    private val delivery = Mutex()

    suspend operator fun invoke(accountId: AccountId): AppResult<Unit> = delivery.withLock {
        notificationLedger.pending(accountId).recordFailure("loadPendingNotifications").then { keys ->
            if (keys.isEmpty()) AppResult.Success(Unit)
            else notificationPublisher.createChannel()
                .recordFailure("createNotificationChannel")
                .then { notifyPendingBuilds(keys) }
        }
    }

    private suspend fun notifyPendingBuilds(keys: List<StoreAppBuildId>): AppResult<Unit> {
        val snapshots = mutableMapOf<StoreAppPackageId, AppResult<StoreAppDetails>>()
        var firstFailure: AppResult.Failure? = null
        for (key in keys) {
            val details = snapshots.getOrPut(key.storeAppPackageId) {
                storeApps.observeStoreAppDetails(key.storeAppPackageId).first().recordFailure("readNotificationApp")
            }
            val publication = details.then { publishIfAllowed(it, key) }
                .then { notificationLedger.markHandled(key).recordFailure("acknowledgeBuildNotification") }
            if (publication is AppResult.Failure && firstFailure == null) firstFailure = publication
        }
        return firstFailure ?: AppResult.Success(Unit)
    }

    private fun publishIfAllowed(details: StoreAppDetails, key: StoreAppBuildId): AppResult<Unit> {
        val notification = details.notificationFor(key) ?: return AppResult.Success(Unit)
        return notificationPublisher.publish(notification).recordFailure("publishStoreAppBuildNotification")
    }
}
