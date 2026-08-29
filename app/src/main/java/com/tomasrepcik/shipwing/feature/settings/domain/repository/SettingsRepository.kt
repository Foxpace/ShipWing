package com.tomasrepcik.shipwing.feature.settings.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.ShipWingSettings
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppNotificationRules
import com.tomasrepcik.shipwing.core.model.TrackNotificationRules
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.model.ThemeMode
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
