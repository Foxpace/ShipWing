package com.tomasrepcik.shipwing.feature.notifications.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.then
import com.tomasrepcik.shipwing.core.model.StoreAppBuildId
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.PublishedBuildNotificationRepository
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.StoreAppBuildNotificationPublisher
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.StoreAppBuildNotificationSource

class NotifyAboutStoreAppBuildsUseCase(
    private val notificationSource: StoreAppBuildNotificationSource,
    private val notificationLedger: PublishedBuildNotificationRepository,
    private val notificationPolicy: StoreAppBuildNotificationPolicy,
    private val notificationPublisher: StoreAppBuildNotificationPublisher,
) {
    suspend operator fun invoke(newStoreAppBuildKeys: List<StoreAppBuildId>): AppResult<Unit> =
        notificationPublisher.createChannel().then { notifyDistinctBuilds(newStoreAppBuildKeys.distinct()) }

    private suspend fun notifyDistinctBuilds(newStoreAppBuildKeys: List<StoreAppBuildId>): AppResult<Unit> {
        for (storeAppBuildKey in newStoreAppBuildKeys) {
            val notificationResult = notificationLedger.wasHandled(storeAppBuildKey).then { wasAlreadyHandled ->
                if (wasAlreadyHandled) AppResult.Success(Unit) else notifyBuildIfNeeded(storeAppBuildKey)
            }
            if (notificationResult is AppResult.Failure) return notificationResult
        }

        return AppResult.Success(Unit)
    }

    private suspend fun notifyBuildIfNeeded(storeAppBuildKey: StoreAppBuildId): AppResult<Unit> =
        notificationSource.notification(storeAppBuildKey).then { storeAppBuildNotification ->
            val publicationResult = if (storeAppBuildNotification == null) {
                AppResult.Success(Unit)
            } else {
                notificationPolicy.allows(storeAppBuildNotification).then { isNotificationAllowed ->
                    if (isNotificationAllowed) {
                        notificationPublisher.publish(storeAppBuildNotification)
                    } else {
                        AppResult.Success(Unit)
                    }
                }
            }
            publicationResult.then { notificationLedger.markHandled(storeAppBuildKey) }
        }
}
