package com.tomasrepcik.shipwing.feature.notifications.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.feature.notifications.domain.model.StoreAppBuildNotification
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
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
