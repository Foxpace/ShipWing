package com.tomasrepcik.shipwing.feature.notifications.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.feature.notifications.domain.model.NewBuildNotification
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first

class NewBuildNotificationPolicy(
    private val settings: SettingsRepository,
) {
    suspend fun allows(notification: NewBuildNotification): AppResult<Boolean> =
        when (val preferences = settings.observeApplicationNotifications(notification.identity).first()) {
            is AppResult.Success -> AppResult.Success(
                preferences.value.rules.statusFor(notification.trackType) == NotificationStatus.ENABLED,
            )
            is AppResult.Failure -> preferences
        }
}
