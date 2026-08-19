package com.tomasrepcik.shipwing.feature.settings.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationNotificationPreferences
import com.tomasrepcik.shipwing.core.model.NotificationPreferences
import com.tomasrepcik.shipwing.core.model.NotificationOverride
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.feature.settings.data.local.PreferenceDao
import com.tomasrepcik.shipwing.feature.settings.data.local.PreferenceEntity
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomSettingsRepository(
    private val dao: PreferenceDao,
    private val dispatchers: DispatchersProvider,
) : SettingsRepository {
    override fun observeSettings(): Flow<AppResult<AppSettings>> = dao.observeAll()
        .map<List<PreferenceEntity>, AppResult<AppSettings>> { values ->
            AppResult.Success(values.toSettings())
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(AppResult.Failure(storageError(throwable)))
        }

    override fun observeApplicationNotifications(
        identity: AppIdentity,
    ): Flow<AppResult<ApplicationNotificationPreferences>> = dao.observeAll()
        .map<List<PreferenceEntity>, AppResult<ApplicationNotificationPreferences>> { values ->
            val global = values.toSettings().notifications
            val override = values.associate { preference -> preference.key to preference.value }
                .get(applicationKey(identity))
                ?.let(NotificationPreferences::decode)
            AppResult.Success(
                ApplicationNotificationPreferences(
                    override = if (override == null) {
                        NotificationOverride.INHERIT_GLOBAL
                    } else {
                        NotificationOverride.CUSTOM
                    },
                    rules = override ?: global,
                ),
            )
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(AppResult.Failure(storageError(throwable)))
        }

    override suspend fun settings(): AppResult<AppSettings> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) { dao.all().toSettings() }
    }

    override suspend fun setPrivacyLock(enabled: Boolean): AppResult<Unit> =
        savePreference(dao, dispatchers, PRIVACY_LOCK, enabled.toString())

    override suspend fun setAllowCellularMetadata(enabled: Boolean): AppResult<Unit> =
        savePreference(dao, dispatchers, ALLOW_CELLULAR_METADATA, enabled.toString())

    override suspend fun setThemeMode(themeMode: ThemeMode): AppResult<Unit> =
        savePreference(dao, dispatchers, THEME_MODE, themeMode.name)

    override suspend fun consumePrivacyBackgroundedAt(): AppResult<Long?> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) {
            dao.consume(PRIVACY_BACKGROUNDED_AT)?.toLongOrNull()
        }
    }

    override suspend fun setPrivacyBackgroundedAt(epochMillis: Long): AppResult<Unit> =
        withContext(dispatchers.io) {
            suspendAppResultOf(::storageError) {
                dao.upsert(PreferenceEntity(PRIVACY_BACKGROUNDED_AT, epochMillis.toString()))
            }
        }

    override suspend fun setTrackNotifications(trackType: TrackType, status: NotificationStatus): AppResult<Unit> =
        savePreference(dao, dispatchers, trackType.preferenceKey(), status.name)

    override suspend fun setApplicationNotifications(
        identity: AppIdentity,
        preferences: NotificationPreferences?,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) {
            val key = applicationKey(identity)
            if (preferences == null) {
                dao.delete(key)
            } else {
                dao.upsert(PreferenceEntity(key, preferences.encode()))
            }
        }
    }

    override suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) { dao.deleteForAccount(accountId.value) }
    }

}

private suspend fun savePreference(
    dao: PreferenceDao,
    dispatchers: DispatchersProvider,
    key: String,
    value: String,
): AppResult<Unit> = withContext(dispatchers.io) {
    suspendAppResultOf(::storageError) { dao.upsert(PreferenceEntity(key, value)) }
}

private fun List<PreferenceEntity>.toSettings(): AppSettings {
    val settings = associate { preference -> preference.key to preference.value }
    return AppSettings(
        privacyLockEnabled = settings[PRIVACY_LOCK].toBoolean(),
        allowCellularMetadata = settings[ALLOW_CELLULAR_METADATA]?.toBoolean() ?: true,
        themeMode = settings[THEME_MODE]
            ?.let { value -> ThemeMode.entries.find { mode -> mode.name == value } }
            ?: ThemeMode.SYSTEM,
        notifications = NotificationPreferences(
            internal = settings.notificationStatus(INTERNAL_NOTIFICATIONS, NotificationStatus.ENABLED),
            closed = settings.notificationStatus(CLOSED_NOTIFICATIONS, NotificationStatus.ENABLED),
            open = settings.notificationStatus(OPEN_NOTIFICATIONS, NotificationStatus.ENABLED),
            production = settings.notificationStatus(PRODUCTION_NOTIFICATIONS, NotificationStatus.DISABLED),
        ),
    )
}

private fun Map<String, String>.notificationStatus(
    key: String,
    default: NotificationStatus,
): NotificationStatus = get(key)
    ?.let { value -> NotificationStatus.entries.find { status -> status.name == value } }
    ?: default

private fun TrackType.preferenceKey(): String = when (this) {
    TrackType.INTERNAL -> INTERNAL_NOTIFICATIONS
    TrackType.CLOSED -> CLOSED_NOTIFICATIONS
    TrackType.OPEN -> OPEN_NOTIFICATIONS
    TrackType.PRODUCTION -> PRODUCTION_NOTIFICATIONS
}

private fun applicationKey(identity: AppIdentity): String =
    "$APPLICATION_NOTIFICATIONS_PREFIX${identity.accountId.value}|${identity.packageName}"

private fun storageError(throwable: Throwable) = AppError(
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
private const val APPLICATION_NOTIFICATIONS_PREFIX = "application_notifications:"
