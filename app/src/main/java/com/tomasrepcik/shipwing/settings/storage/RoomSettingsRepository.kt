package com.tomasrepcik.shipwing.settings.storage

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.emitFailureOrThrowCancellation
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.settings.ShipWingSettings
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.settings.ThemeMode
import com.tomasrepcik.shipwing.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomSettingsRepository(
    private val localSettings: ShipWingSettingsDao,
    private val dispatchers: DispatchersProvider,
) : SettingsRepository {
    override fun observeSelectedTracks(): Flow<AppResult<Map<StoreAppPackageId, String>>> = localSettings.observeAll()
        .map<List<ShipWingSettingEntity>, AppResult<Map<StoreAppPackageId, String>>> { localSettingEntities ->
            val selectedTracks = localSettingEntities.mapNotNull(ShipWingSettingEntity::toSelectedTrack).toMap()
            AppResult.Success(selectedTracks)
        }.catch { throwable -> emitFailureOrThrowCancellation(throwable, ::mapStorageError) }

    override suspend fun selectTrack(storeAppPackageId: StoreAppPackageId, track: String): AppResult<Unit> =
        saveSetting(
            localSettings,
            dispatchers,
            storeAppPackageId.selectedTrackSettingKey(),
            track,
        )

    override suspend fun rememberDefaultTrack(
        storeAppPackageId: StoreAppPackageId,
        track: String,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapStorageError) {
            val settingToWrite = ShipWingSettingEntity(storeAppPackageId.selectedTrackSettingKey(), track)
            localSettings.insertIfMissing(settingToWrite)
        }
    }

    override fun observeSettings(): Flow<AppResult<ShipWingSettings>> = localSettings.observeAll()
        .map<List<ShipWingSettingEntity>, AppResult<ShipWingSettings>> { localSettingEntities ->
            AppResult.Success(localSettingEntities.toSettings())
        }.catch { throwable -> emitFailureOrThrowCancellation(throwable, ::mapStorageError) }

    override suspend fun settings(): AppResult<ShipWingSettings> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapStorageError) { localSettings.all().toSettings() }
    }

    override suspend fun markIntroductionSeen(): AppResult<Unit> =
        saveSetting(localSettings, dispatchers, INTRODUCTION_SEEN, "true")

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
        introductionSeen = localSettingsByKey[INTRODUCTION_SEEN].toBoolean(),
        privacyLockEnabled = localSettingsByKey[PRIVACY_LOCK].toBoolean(),
        allowCellularMetadata = localSettingsByKey[ALLOW_CELLULAR_METADATA]?.toBoolean() ?: true,
        themeMode = localSettingsByKey[THEME_MODE]
            ?.let { localThemeModeName ->
                ThemeMode.entries.find { themeMode -> themeMode.name == localThemeModeName }
            }
            ?: ThemeMode.SYSTEM,
    )
}

private fun mapStorageError(throwable: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Settings storage operation failed",
    cause = throwable,
)

internal const val INTRODUCTION_SEEN = "introduction_seen"
private const val PRIVACY_LOCK = "privacy_lock"
private const val PRIVACY_BACKGROUNDED_AT = "privacy_backgrounded_at"
private const val ALLOW_CELLULAR_METADATA = "allow_cellular_metadata"
private const val THEME_MODE = "theme_mode"
