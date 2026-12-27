package com.tomasrepcik.shipwing.settings

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeSelectedTracks(): Flow<AppResult<Map<StoreAppPackageId, String>>>
    suspend fun selectTrack(storeAppPackageId: StoreAppPackageId, track: String): AppResult<Unit>
    suspend fun rememberDefaultTrack(storeAppPackageId: StoreAppPackageId, track: String): AppResult<Unit>
    fun observeSettings(): Flow<AppResult<ShipWingSettings>>
    suspend fun settings(): AppResult<ShipWingSettings>
    suspend fun markIntroductionSeen(): AppResult<Unit>
    suspend fun setPrivacyLock(enabled: Boolean): AppResult<Unit>
    suspend fun setAllowCellularMetadata(enabled: Boolean): AppResult<Unit>
    suspend fun setThemeMode(themeMode: ThemeMode): AppResult<Unit>
    suspend fun consumePrivacyBackgroundedAt(): AppResult<Long?>
    suspend fun setPrivacyBackgroundedAt(epochMillis: Long): AppResult<Unit>
}
