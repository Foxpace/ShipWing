package com.tomasrepcik.shipwing.notifications

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.settings.NotificationStatus
import com.tomasrepcik.shipwing.notifications.StoreAppBuildNotification
import com.tomasrepcik.shipwing.settings.SettingsRepository
import kotlinx.coroutines.flow.first

class StoreAppBuildNotificationPolicy(
    private val settingsRepository: SettingsRepository,
) {
    suspend fun allows(storeAppBuildNotification: StoreAppBuildNotification): AppResult<Boolean> =
        when (
            val storeAppNotificationRulesResult = settingsRepository
                .observeStoreAppNotifications(storeAppBuildNotification.storeAppPackageId)
                .first()
        ) {
            is AppResult.Success -> AppResult.Success(
                storeAppNotificationRulesResult.value.trackRules.statusFor(storeAppBuildNotification.trackType) ==
                    NotificationStatus.ENABLED,
            )
            is AppResult.Failure -> storeAppNotificationRulesResult
        }
}
