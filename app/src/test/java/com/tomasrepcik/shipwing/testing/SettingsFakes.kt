package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.settings.SecureDataEraser
import com.tomasrepcik.shipwing.settings.SettingsRepository
import com.tomasrepcik.shipwing.settings.ShipWingSettings
import com.tomasrepcik.shipwing.settings.ThemeMode
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSettingsRepository(
    initialSettings: AppResult<ShipWingSettings> = AppResult.Success(ShipWingSettings()),
    backgroundedAt: Long? = null,
    private val recordBackgroundedResult: AppResult<Unit> = AppResult.Success(Unit),
) : SettingsRepository {
    val selectedTracks = MutableStateFlow<AppResult<Map<StoreAppPackageId, String>>>(AppResult.Success(emptyMap()))
    override fun observeSelectedTracks() = selectedTracks
    override suspend fun selectTrack(storeAppPackageId: StoreAppPackageId, track: String): AppResult<Unit> {
        val current = selectedTracks.value
        if (current is AppResult.Failure) return current
        selectedTracks.value = AppResult.Success((current as AppResult.Success).value + (storeAppPackageId to track))
        return AppResult.Success(Unit)
    }
    override suspend fun rememberDefaultTrack(storeAppPackageId: StoreAppPackageId, track: String): AppResult<Unit> {
        val current = selectedTracks.value
        if (current is AppResult.Failure) return current
        if (storeAppPackageId in (current as AppResult.Success).value) return AppResult.Success(Unit)
        return selectTrack(storeAppPackageId, track)
    }
    val settingsState = MutableStateFlow(initialSettings)
    private var lastBackgroundTime: Long? = backgroundedAt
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

    override suspend fun settings(): AppResult<ShipWingSettings> = settingsState.value

    override suspend fun markIntroductionSeen() = updateSettings { it.copy(introductionSeen = true) }

    override suspend fun setPrivacyLock(enabled: Boolean) = updateSettings { current ->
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
        val previous = lastBackgroundTime
        lastBackgroundTime = null
        return AppResult.Success(previous)
    }

    override suspend fun setPrivacyBackgroundedAt(epochMillis: Long): AppResult<Unit> {
        if (recordBackgroundedResult is AppResult.Failure) return recordBackgroundedResult
        recordedBackgroundedAt = epochMillis
        lastBackgroundTime = epochMillis
        return AppResult.Success(Unit)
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
