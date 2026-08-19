package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.ApplicationNotificationPreferences
import com.tomasrepcik.shipwing.core.model.NotificationPreferences
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SecureDataEraser
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSettingsRepository(
    initialSettings: AppResult<AppSettings> = AppResult.Success(AppSettings()),
    initialNotifications: AppResult<ApplicationNotificationPreferences> =
        AppResult.Success(ApplicationNotificationPreferences()),
) : SettingsRepository {
    val settingsState = MutableStateFlow(initialSettings)
    val notifications = MutableStateFlow(initialNotifications)
    var backgroundedResult: AppResult<Long?> = AppResult.Success(null)
    var saveNotificationsResult: AppResult<Unit> = AppResult.Success(Unit)
    val savedNotifications = mutableListOf<NotificationPreferences?>()
    val observedNotificationIdentities = mutableListOf<AppIdentity>()
    var consumeBackgroundedCalls = 0
        private set
    var recordedBackgroundedAt: Long? = null
        private set

    override fun observeSettings(): Flow<AppResult<AppSettings>> = settingsState

    override fun observeApplicationNotifications(
        identity: AppIdentity,
    ): Flow<AppResult<ApplicationNotificationPreferences>> {
        observedNotificationIdentities += identity
        return notifications
    }

    override suspend fun settings(): AppResult<AppSettings> = settingsState.value

    override suspend fun setPrivacyLock(enabled: Boolean): AppResult<Unit> = updateSettings { current ->
        current.copy(privacyLockEnabled = enabled)
    }

    override suspend fun setAllowCellularMetadata(enabled: Boolean): AppResult<Unit> = updateSettings { current ->
        current.copy(allowCellularMetadata = enabled)
    }

    override suspend fun setThemeMode(themeMode: ThemeMode): AppResult<Unit> = updateSettings { current ->
        current.copy(themeMode = themeMode)
    }

    override suspend fun consumePrivacyBackgroundedAt(): AppResult<Long?> {
        consumeBackgroundedCalls += 1
        return backgroundedResult
    }

    override suspend fun setPrivacyBackgroundedAt(epochMillis: Long): AppResult<Unit> {
        recordedBackgroundedAt = epochMillis
        return AppResult.Success(Unit)
    }

    override suspend fun setTrackNotifications(trackType: TrackType, enabled: Boolean): AppResult<Unit> =
        updateSettings { current ->
            val notifications = when (trackType) {
                TrackType.INTERNAL -> current.notifications.copy(internal = enabled)
                TrackType.CLOSED -> current.notifications.copy(closed = enabled)
                TrackType.OPEN -> current.notifications.copy(open = enabled)
                TrackType.PRODUCTION -> current.notifications.copy(production = enabled)
            }
            current.copy(notifications = notifications)
        }

    override suspend fun setApplicationNotifications(
        identity: AppIdentity,
        preferences: NotificationPreferences?,
    ): AppResult<Unit> {
        savedNotifications += preferences
        return saveNotificationsResult
    }

    override suspend fun deleteForAccount(accountId: AccountId) = AppResult.Success(Unit)

    private fun updateSettings(transform: (AppSettings) -> AppSettings): AppResult<Unit> {
        val current = settingsState.value
        if (current is AppResult.Failure) return current
        settingsState.value = AppResult.Success(transform((current as AppResult.Success).value))
        return AppResult.Success(Unit)
    }
}

class FakeSecureDataEraser(
    var result: AppResult<Unit> = AppResult.Success(Unit),
) : SecureDataEraser {
    var eraseCalls = 0
        private set

    override suspend fun eraseAll(): AppResult<Unit> {
        eraseCalls += 1
        return result
    }
}
