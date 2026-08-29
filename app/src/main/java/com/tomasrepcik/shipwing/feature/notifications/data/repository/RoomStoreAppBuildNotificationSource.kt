package com.tomasrepcik.shipwing.feature.notifications.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppBuildId
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppDao
import com.tomasrepcik.shipwing.feature.notifications.domain.model.StoreAppBuildNotification
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.StoreAppBuildNotificationSource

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
