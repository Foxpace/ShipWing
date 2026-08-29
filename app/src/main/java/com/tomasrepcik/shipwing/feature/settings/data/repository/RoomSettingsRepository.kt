package com.tomasrepcik.shipwing.feature.settings.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.emitFailureOrThrowCancellation
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.model.ShipWingSettings
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppNotificationRules
import com.tomasrepcik.shipwing.core.model.TrackNotificationRules
import com.tomasrepcik.shipwing.core.model.StoreAppNotificationRuleMode
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.feature.settings.data.local.ShipWingSettingsDao
import com.tomasrepcik.shipwing.feature.settings.data.local.ShipWingSettingEntity
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomSettingsRepository(
    private val localSettings: ShipWingSettingsDao,
    private val dispatchers: DispatchersProvider,
) : SettingsRepository {
    override fun observeSettings(): Flow<AppResult<ShipWingSettings>> = localSettings.observeAll()
        .map<List<ShipWingSettingEntity>, AppResult<ShipWingSettings>> { localSettingEntities ->
            AppResult.Success(localSettingEntities.toSettings())
        }.catch { throwable -> emitFailureOrThrowCancellation(throwable, ::mapStorageError) }

    override fun observeStoreAppNotifications(
        storeAppPackageId: StoreAppPackageId,
    ): Flow<AppResult<StoreAppNotificationRules>> = localSettings.observeAll()
        .map<List<ShipWingSettingEntity>, AppResult<StoreAppNotificationRules>> { localSettingEntities ->
            val globalTrackNotificationRules = localSettingEntities.toSettings().trackNotificationRules
            val localStoreAppTrackRules = localSettingEntities
                .associate { localSetting -> localSetting.key to localSetting.value }
                .get(createStoreAppSettingsKey(storeAppPackageId))
                ?.let(TrackNotificationRules::decode)

            AppResult.Success(
                StoreAppNotificationRules(
                    mode = if (localStoreAppTrackRules == null) {
                        StoreAppNotificationRuleMode.INHERIT_GLOBAL
                    } else {
                        StoreAppNotificationRuleMode.CUSTOM
                    },
                    trackRules = localStoreAppTrackRules ?: globalTrackNotificationRules,
                ),
            )
        }.catch { throwable -> emitFailureOrThrowCancellation(throwable, ::mapStorageError) }

    override suspend fun settings(): AppResult<ShipWingSettings> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapStorageError) { localSettings.all().toSettings() }
    }

    override suspend fun setPrivacyLock(enabled: Boolean): AppResult<Unit> =
        saveSetting(localSettings, dispatchers, PRIVACY_LOCK, enabled.toString())

    override suspend fun setAllowCellularMetadata(enabled: Boolean): AppResult<Unit> =
        saveSetting(localSettings, dispatchers, ALLOW_CELLULAR_METADATA, enabled.toString())

    override suspend fun setThemeMode(themeMode: ThemeMode): AppResult<Unit> =
        saveSetting(localSettings, dispatchers, THEME_MODE, themeMode.name)

    override suspend fun consumePrivacyBackgroundedAt(): AppResult<Long?> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapStorageError) {
            localSettings.consume(PRIVACY_BACKGROUNDED_AT)?.toLongOrNull()
        }
    }

    override suspend fun setPrivacyBackgroundedAt(epochMillis: Long): AppResult<Unit> =
        withContext(dispatchers.io) {
            runSuspendAsAppResult(::mapStorageError) {
                val settingToWrite = ShipWingSettingEntity(PRIVACY_BACKGROUNDED_AT, epochMillis.toString())
                localSettings.upsert(settingToWrite)
            }
        }

    override suspend fun setTrackNotifications(trackType: TrackType, status: NotificationStatus): AppResult<Unit> =
        saveSetting(localSettings, dispatchers, trackType.settingKey(), status.name)

    override suspend fun setStoreAppNotifications(
        storeAppPackageId: StoreAppPackageId,
        trackRules: TrackNotificationRules?,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapStorageError) {
            val settingKey = createStoreAppSettingsKey(storeAppPackageId)

            if (trackRules == null) {
                localSettings.delete(settingKey)
            } else {
                val settingToWrite = ShipWingSettingEntity(settingKey, trackRules.encode())
                localSettings.upsert(settingToWrite)
            }
        }
    }

}

private suspend fun saveSetting(
    localSettings: ShipWingSettingsDao,
    dispatchers: DispatchersProvider,
    settingKey: String,
    valueToWrite: String,
): AppResult<Unit> = withContext(dispatchers.io) {
    runSuspendAsAppResult(::mapStorageError) {
        val settingToWrite = ShipWingSettingEntity(settingKey, valueToWrite)
        localSettings.upsert(settingToWrite)
    }
}

private fun List<ShipWingSettingEntity>.toSettings(): ShipWingSettings {
    val localSettingsByKey = associate { localSetting ->
        localSetting.key to localSetting.value
    }

    return ShipWingSettings(
        privacyLockEnabled = localSettingsByKey[PRIVACY_LOCK].toBoolean(),
        allowCellularMetadata = localSettingsByKey[ALLOW_CELLULAR_METADATA]?.toBoolean() ?: true,
        themeMode = localSettingsByKey[THEME_MODE]
            ?.let { localThemeModeName ->
                ThemeMode.entries.find { themeMode -> themeMode.name == localThemeModeName }
            }
            ?: ThemeMode.SYSTEM,
        trackNotificationRules = TrackNotificationRules(
            internal = localSettingsByKey.notificationStatus(INTERNAL_NOTIFICATIONS, NotificationStatus.ENABLED),
            closed = localSettingsByKey.notificationStatus(CLOSED_NOTIFICATIONS, NotificationStatus.ENABLED),
            open = localSettingsByKey.notificationStatus(OPEN_NOTIFICATIONS, NotificationStatus.ENABLED),
            production = localSettingsByKey.notificationStatus(
                PRODUCTION_NOTIFICATIONS,
                NotificationStatus.DISABLED,
            ),
        ),
    )
}

private fun Map<String, String>.notificationStatus(
    key: String,
    default: NotificationStatus,
): NotificationStatus = get(key)
    ?.let { localNotificationStatusName ->
        NotificationStatus.entries.find { status -> status.name == localNotificationStatusName }
    }
    ?: default

private fun TrackType.settingKey(): String = when (this) {
    TrackType.INTERNAL -> INTERNAL_NOTIFICATIONS
    TrackType.CLOSED -> CLOSED_NOTIFICATIONS
    TrackType.OPEN -> OPEN_NOTIFICATIONS
    TrackType.PRODUCTION -> PRODUCTION_NOTIFICATIONS
}

private fun createStoreAppSettingsKey(storeAppPackageId: StoreAppPackageId): String =
    "$STORE_APP_NOTIFICATIONS_PREFIX${storeAppPackageId.accountId.value}|${storeAppPackageId.packageName}"

private fun mapStorageError(throwable: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Settings storage operation failed",
    cause = throwable,
)

private const val PRIVACY_LOCK = "privacy_lock"
private const val PRIVACY_BACKGROUNDED_AT = "privacy_backgrounded_at"
private const val ALLOW_CELLULAR_METADATA = "allow_cellular_metadata"
private const val THEME_MODE = "theme_mode"
private const val INTERNAL_NOTIFICATIONS = "internal_notifications"
private const val CLOSED_NOTIFICATIONS = "closed_notifications"
private const val OPEN_NOTIFICATIONS = "open_notifications"
private const val PRODUCTION_NOTIFICATIONS = "production_notifications"
private const val STORE_APP_NOTIFICATIONS_PREFIX = "application_notifications:"
