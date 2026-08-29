package com.tomasrepcik.shipwing.notifications.storage

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.accounts.storage.AccountDao
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppDao
import com.tomasrepcik.shipwing.notifications.StoreAppBuildNotification
import com.tomasrepcik.shipwing.notifications.StoreAppBuildNotificationSource

class RoomStoreAppBuildNotificationSource(
    private val localStoreApps: StoreAppDao,
    private val localAccounts: AccountDao,
) : StoreAppBuildNotificationSource {
    override suspend fun notification(key: StoreAppBuildId): AppResult<StoreAppBuildNotification?> =
        runSuspendAsAppResult(::mapStorageError) {
            val localStoreAppBuild = localStoreApps.storeAppBuild(
                key.accountId.value,
                key.packageName,
                key.track,
                key.versionCode,
            )
                ?: return@runSuspendAsAppResult null
            val localStoreAppPackage = localStoreApps.storeAppPackage(key.accountId.value, key.packageName)
                ?: return@runSuspendAsAppResult null
            val localAccount = localAccounts.account(key.accountId.value) ?: return@runSuspendAsAppResult null
            val notificationTrackType = TrackType.entries.firstOrNull { type ->
                type.name == localStoreAppBuild.trackType
            }
                ?: return@runSuspendAsAppResult null
            StoreAppBuildNotification(
                key = key,
                storeAppPackageId = StoreAppPackageId(key.accountId, key.packageName),
                storeAppName = localStoreAppPackage.storeAppName,
                accountLabel = localAccount.label,
                track = localStoreAppBuild.track,
                trackType = notificationTrackType,
                releaseName = localStoreAppBuild.releaseName,
                versionCode = localStoreAppBuild.versionCode,
            )
        }

    private fun mapStorageError(cause: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Unable to load new-build notification data",
        cause = cause,
    )
}
