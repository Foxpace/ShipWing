package com.tomasrepcik.shipwing.settings

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.settings.ShipWingSettings
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.settings.StoreAppNotificationRules
import com.tomasrepcik.shipwing.settings.TrackNotificationRules
import com.tomasrepcik.shipwing.settings.NotificationStatus
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.settings.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeSettings(): Flow<AppResult<ShipWingSettings>>
    fun observeStoreAppNotifications(storeAppPackageId: StoreAppPackageId): Flow<AppResult<StoreAppNotificationRules>>
    suspend fun settings(): AppResult<ShipWingSettings>
    suspend fun setPrivacyLock(enabled: Boolean): AppResult<Unit>
    suspend fun setAllowCellularMetadata(enabled: Boolean): AppResult<Unit>
    suspend fun setThemeMode(themeMode: ThemeMode): AppResult<Unit>
    suspend fun consumePrivacyBackgroundedAt(): AppResult<Long?>
    suspend fun setPrivacyBackgroundedAt(epochMillis: Long): AppResult<Unit>
    suspend fun setTrackNotifications(trackType: TrackType, status: NotificationStatus): AppResult<Unit>
    suspend fun setStoreAppNotifications(
        storeAppPackageId: StoreAppPackageId,
        trackRules: TrackNotificationRules?,
    ): AppResult<Unit>
}
