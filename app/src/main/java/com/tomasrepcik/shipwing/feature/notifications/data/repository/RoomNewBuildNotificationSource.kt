package com.tomasrepcik.shipwing.feature.notifications.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.notifications.domain.model.NewBuildNotification
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationSource

class RoomNewBuildNotificationSource(
    private val catalog: CatalogDao,
    private val accounts: AccountDao,
) : NewBuildNotificationSource {
    override suspend fun notification(key: ReleaseKey): AppResult<NewBuildNotification?> =
        suspendAppResultOf(::storageError) {
            val release = catalog.release(key.accountId.value, key.packageName, key.track, key.versionCode)
                ?: return@suspendAppResultOf null
            val application = catalog.application(key.accountId.value, key.packageName)
                ?: return@suspendAppResultOf null
            val account = accounts.account(key.accountId.value) ?: return@suspendAppResultOf null
            val trackType = TrackType.entries.firstOrNull { type -> type.name == release.trackType }
                ?: return@suspendAppResultOf null
            NewBuildNotification(
                key = key,
                identity = AppIdentity(key.accountId, key.packageName),
                applicationName = application.displayName,
                accountLabel = account.label,
                track = release.track,
                trackType = trackType,
                releaseName = release.releaseName,
                versionCode = release.versionCode,
            )
        }

    private fun storageError(cause: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Unable to load new-build notification data",
        cause = cause,
    )
}
