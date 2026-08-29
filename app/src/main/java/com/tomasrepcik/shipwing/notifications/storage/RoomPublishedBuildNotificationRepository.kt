package com.tomasrepcik.shipwing.notifications.storage

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.notifications.storage.PublishedBuildNotificationDao
import com.tomasrepcik.shipwing.notifications.storage.PublishedBuildNotificationEntity
import com.tomasrepcik.shipwing.notifications.PublishedBuildNotificationRepository

class RoomPublishedBuildNotificationRepository(
    private val publishedBuildNotifications: PublishedBuildNotificationDao,
) : PublishedBuildNotificationRepository {
    override suspend fun wasHandled(key: StoreAppBuildId): AppResult<Boolean> =
        runSuspendAsAppResult(::mapStorageError) {
            publishedBuildNotifications.count(
                key.accountId.value,
                key.packageName,
                key.track,
                key.versionCode,
            ) > 0
        }

    override suspend fun markHandled(key: StoreAppBuildId): AppResult<Unit> = runSuspendAsAppResult(::mapStorageError) {
        val publishedBuildNotificationToWrite = PublishedBuildNotificationEntity(
            accountId = key.accountId.value,
            packageName = key.packageName,
            track = key.track,
            versionCode = key.versionCode,
        )
        publishedBuildNotifications.insert(publishedBuildNotificationToWrite)
    }

    private fun mapStorageError(cause: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Unable to update new-build notification state",
        cause = cause,
    )
}
