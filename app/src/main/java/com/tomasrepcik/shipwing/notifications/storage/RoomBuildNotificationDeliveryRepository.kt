package com.tomasrepcik.shipwing.notifications.storage

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.notifications.BuildNotificationDeliveryRepository
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId

class RoomBuildNotificationDeliveryRepository(
    private val deliveries: BuildNotificationDeliveryDao,
) : BuildNotificationDeliveryRepository {
    override suspend fun pending(accountId: AccountId): AppResult<List<StoreAppBuildId>> =
        runSuspendAsAppResult(::mapStorageError) {
            deliveries.pending(accountId.value).map {
                StoreAppBuildId(accountId, it.packageName, it.track, it.versionCode)
            }
        }

    override suspend fun markHandled(key: StoreAppBuildId): AppResult<Unit> = runSuspendAsAppResult(::mapStorageError) {
        deliveries.markHandled(key.accountId.value, key.packageName, key.track, key.versionCode)
    }

    private fun mapStorageError(cause: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Unable to update new-build notification state",
        cause = cause,
    )
}
