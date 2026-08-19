package com.tomasrepcik.shipwing.feature.notifications.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationLedger
import com.tomasrepcik.shipwing.feature.settings.data.local.PreferenceDao
import com.tomasrepcik.shipwing.feature.settings.data.local.PreferenceEntity

class RoomNewBuildNotificationLedger(
    private val preferences: PreferenceDao,
) : NewBuildNotificationLedger {
    override suspend fun wasHandled(key: ReleaseKey): AppResult<Boolean> = suspendAppResultOf(::storageError) {
        preferences.all().any { preference -> preference.key == key.preferenceKey() }
    }

    override suspend fun markHandled(key: ReleaseKey): AppResult<Unit> = suspendAppResultOf(::storageError) {
        preferences.upsert(PreferenceEntity(key.preferenceKey(), true.toString()))
    }

    private fun ReleaseKey.preferenceKey(): String =
        "$SENT_PREFIX${accountId.value}|$packageName|$track|$versionCode"

    private fun storageError(cause: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Unable to update new-build notification state",
        cause = cause,
    )

    private companion object {
        private const val SENT_PREFIX = "notification_sent:"
    }
}
