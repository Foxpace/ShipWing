package com.tomasrepcik.shipwing.feature.settings.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationNotificationPreferences
import com.tomasrepcik.shipwing.core.model.NotificationPreferences
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.AccountId
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeSettings(): Flow<AppResult<AppSettings>>
    fun observeApplicationNotifications(identity: AppIdentity): Flow<AppResult<ApplicationNotificationPreferences>>
    suspend fun settings(): AppResult<AppSettings>
    suspend fun setPrivacyLock(enabled: Boolean): AppResult<Unit>
    suspend fun setAllowCellularMetadata(enabled: Boolean): AppResult<Unit>
    suspend fun setThemeMode(themeMode: ThemeMode): AppResult<Unit>
    suspend fun consumePrivacyBackgroundedAt(): AppResult<Long?>
    suspend fun setPrivacyBackgroundedAt(epochMillis: Long): AppResult<Unit>
    suspend fun setTrackNotifications(trackType: TrackType, status: NotificationStatus): AppResult<Unit>
    suspend fun setApplicationNotifications(
        identity: AppIdentity,
        preferences: NotificationPreferences?,
    ): AppResult<Unit>
    suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit>
}
