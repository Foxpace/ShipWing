package com.tomasrepcik.shipwing.feature.settings.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

data class PrivacyStartupState(
    val settings: AppSettings,
    val shouldLock: Boolean,
)

class PrivacyLockCoordinator(
    private val settings: SettingsRepository,
) {
    fun observeSettings(): Flow<AppResult<AppSettings>> = settings.observeSettings()

    suspend fun initialize(nowEpochMillis: Long): AppResult<PrivacyStartupState> {
        val current = settings.settings()
        if (current is AppResult.Failure) return current
        val backgrounded = settings.consumePrivacyBackgroundedAt()
        if (backgrounded is AppResult.Failure) return backgrounded
        val appSettings = (current as AppResult.Success).value
        return AppResult.Success(
            PrivacyStartupState(
                settings = appSettings,
                shouldLock = shouldPrivacyLock(
                    enabled = appSettings.privacyLockEnabled,
                    backgroundedAtEpochMillis = (backgrounded as AppResult.Success).value,
                    nowEpochMillis = nowEpochMillis,
                ),
            ),
        )
    }

    suspend fun recordBackgroundedAt(epochMillis: Long): AppResult<Unit> =
        settings.setPrivacyBackgroundedAt(epochMillis)

    suspend fun consumeBackgroundedAt(): AppResult<Long?> = settings.consumePrivacyBackgroundedAt()

    fun shouldLock(enabled: Boolean, backgroundedAtEpochMillis: Long?, nowEpochMillis: Long): Boolean =
        shouldPrivacyLock(enabled, backgroundedAtEpochMillis, nowEpochMillis)
}

const val PRIVACY_LOCK_TIMEOUT_MILLIS = 10 * 60 * 1000L

fun shouldPrivacyLock(
    enabled: Boolean,
    backgroundedAtEpochMillis: Long?,
    nowEpochMillis: Long,
): Boolean {
    if (!enabled || backgroundedAtEpochMillis == null) return false
    val elapsed = nowEpochMillis - backgroundedAtEpochMillis
    return elapsed < 0L || elapsed >= PRIVACY_LOCK_TIMEOUT_MILLIS
}
