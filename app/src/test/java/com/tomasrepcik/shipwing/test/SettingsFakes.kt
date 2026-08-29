package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.ShipWingSettings
import com.tomasrepcik.shipwing.core.model.StoreAppNotificationRules
import com.tomasrepcik.shipwing.core.model.TrackNotificationRules
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SecureDataEraser
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSettingsRepository(
    initialSettings: AppResult<ShipWingSettings> = AppResult.Success(ShipWingSettings()),
    initialNotifications: AppResult<StoreAppNotificationRules> =
        AppResult.Success(StoreAppNotificationRules()),
) : SettingsRepository {
    val settingsState = MutableStateFlow(initialSettings)
    val storeAppNotificationRules = MutableStateFlow(initialNotifications)
    var backgroundedResult: AppResult<Long?> = AppResult.Success(null)
    var setPrivacyLockResult: AppResult<Unit> = AppResult.Success(Unit)
    var recordBackgroundedResult: AppResult<Unit> = AppResult.Success(Unit)
    var saveStoreAppNotificationsResult: AppResult<Unit> = AppResult.Success(Unit)
    val savedTrackRules = mutableListOf<TrackNotificationRules?>()
    val observedStoreAppPackageIds = mutableListOf<StoreAppPackageId>()
    var consumeBackgroundedCalls = 0
        private set
    var recordedBackgroundedAt: Long? = null
        private set
    var observeSettingsCalls = 0
        private set

    override fun observeSettings(): Flow<AppResult<ShipWingSettings>> {
        observeSettingsCalls += 1
        return settingsState
    }

    override fun observeStoreAppNotifications(
        storeAppPackageId: StoreAppPackageId,
    ): Flow<AppResult<StoreAppNotificationRules>> {
        observedStoreAppPackageIds += storeAppPackageId
        return storeAppNotificationRules
    }

    override suspend fun settings(): AppResult<ShipWingSettings> = settingsState.value

    override suspend fun setPrivacyLock(enabled: Boolean): AppResult<Unit> {
        if (setPrivacyLockResult is AppResult.Failure) return setPrivacyLockResult
        return updateSettings { current -> current.copy(privacyLockEnabled = enabled) }
    }

    override suspend fun setAllowCellularMetadata(enabled: Boolean): AppResult<Unit> = updateSettings { current ->
        current.copy(allowCellularMetadata = enabled)
    }

    override suspend fun setThemeMode(themeMode: ThemeMode): AppResult<Unit> = updateSettings { current ->
        current.copy(themeMode = themeMode)
    }

    override suspend fun consumePrivacyBackgroundedAt(): AppResult<Long?> {
        consumeBackgroundedCalls += 1
        val result = backgroundedResult
        if (result is AppResult.Success) backgroundedResult = AppResult.Success(null)
        return result
    }

    override suspend fun setPrivacyBackgroundedAt(epochMillis: Long): AppResult<Unit> {
        if (recordBackgroundedResult is AppResult.Failure) return recordBackgroundedResult
        recordedBackgroundedAt = epochMillis
        backgroundedResult = AppResult.Success(epochMillis)
        return AppResult.Success(Unit)
    }

    override suspend fun setTrackNotifications(trackType: TrackType, status: NotificationStatus): AppResult<Unit> =
        updateSettings { current ->
            val updatedTrackRules = current.trackNotificationRules.copyWithStatus(trackType, status)
            current.copy(trackNotificationRules = updatedTrackRules)
        }

    override suspend fun setStoreAppNotifications(
        storeAppPackageId: StoreAppPackageId,
        trackRules: TrackNotificationRules?,
    ): AppResult<Unit> {
        savedTrackRules += trackRules
        return saveStoreAppNotificationsResult
    }


    private fun updateSettings(transform: (ShipWingSettings) -> ShipWingSettings): AppResult<Unit> {
        val currentSettingsResult = settingsState.value
        if (currentSettingsResult is AppResult.Failure) return currentSettingsResult
        settingsState.value = AppResult.Success(transform((currentSettingsResult as AppResult.Success).value))
        return AppResult.Success(Unit)
    }
}

class FakeSecureDataEraser(
    var eraseResult: AppResult<Unit> = AppResult.Success(Unit),
) : SecureDataEraser {
    var eraseCalls = 0
        private set

    override suspend fun eraseAll(): AppResult<Unit> {
        eraseCalls += 1
        return eraseResult
    }
}
