package com.tomasrepcik.shipwing.feature.notifications.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.model.StoreAppBuildId
import com.tomasrepcik.shipwing.feature.notifications.data.local.PublishedBuildNotificationDao
import com.tomasrepcik.shipwing.feature.notifications.data.local.PublishedBuildNotificationEntity
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.PublishedBuildNotificationRepository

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
