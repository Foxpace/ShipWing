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
import org.json.JSONObject

@Suppress("TooManyFunctions")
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
                ?.let(::decodeNotificationPreferences)
            AppResult.Success(
                ApplicationNotificationPreferences(
                    usesOverride = override != null,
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

    override suspend fun setPrivacyLock(enabled: Boolean): AppResult<Unit> = save(PRIVACY_LOCK, enabled)

    override suspend fun setAllowCellularMetadata(enabled: Boolean): AppResult<Unit> =
        save(ALLOW_CELLULAR_METADATA, enabled)

    override suspend fun setThemeMode(themeMode: ThemeMode): AppResult<Unit> =
        save(THEME_MODE, themeMode.name)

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

    override suspend fun setTrackNotifications(trackType: TrackType, enabled: Boolean): AppResult<Unit> =
        save(trackType.preferenceKey(), enabled)

    override suspend fun setApplicationNotifications(
        identity: AppIdentity,
        preferences: NotificationPreferences?,
    ): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) {
            val key = applicationKey(identity)
            if (preferences == null) {
                dao.delete(key)
            } else {
                dao.upsert(PreferenceEntity(key, encodeNotificationPreferences(preferences)))
            }
        }
    }

    override suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) { dao.deleteForAccount(accountId.value) }
    }

    private suspend fun save(key: String, enabled: Boolean): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) { dao.upsert(PreferenceEntity(key, enabled.toString())) }
    }

    private suspend fun save(key: String, value: String): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) { dao.upsert(PreferenceEntity(key, value)) }
    }

    private fun List<PreferenceEntity>.toSettings(): AppSettings {
        val settings = associate { preference -> preference.key to preference.value }
        val legacyTesting = settings[LEGACY_TESTING_NOTIFICATIONS]?.toBoolean() ?: true
        return AppSettings(
            privacyLockEnabled = settings[PRIVACY_LOCK].toBoolean(),
            allowCellularMetadata = settings[ALLOW_CELLULAR_METADATA]?.toBoolean() ?: true,
            themeMode = settings[THEME_MODE]
                ?.let { value -> ThemeMode.entries.find { mode -> mode.name == value } }
                ?: ThemeMode.SYSTEM,
            notifications = NotificationPreferences(
                internal = settings[INTERNAL_NOTIFICATIONS]?.toBoolean() ?: legacyTesting,
                closed = settings[CLOSED_NOTIFICATIONS]?.toBoolean() ?: legacyTesting,
                open = settings[OPEN_NOTIFICATIONS]?.toBoolean() ?: legacyTesting,
                production = settings[PRODUCTION_NOTIFICATIONS].toBoolean(),
            ),
        )
    }

    private fun TrackType.preferenceKey(): String = when (this) {
        TrackType.INTERNAL -> INTERNAL_NOTIFICATIONS
        TrackType.CLOSED -> CLOSED_NOTIFICATIONS
        TrackType.OPEN -> OPEN_NOTIFICATIONS
        TrackType.PRODUCTION -> PRODUCTION_NOTIFICATIONS
    }

    private fun applicationKey(identity: AppIdentity): String =
        "$APPLICATION_NOTIFICATIONS_PREFIX${identity.accountId.value}|${identity.packageName}"

    private fun encodeNotificationPreferences(preferences: NotificationPreferences): String = JSONObject()
        .put(INTERNAL_FIELD, preferences.internal)
        .put(CLOSED_FIELD, preferences.closed)
        .put(OPEN_FIELD, preferences.open)
        .put(PRODUCTION_FIELD, preferences.production)
        .toString()

    private fun decodeNotificationPreferences(value: String): NotificationPreferences {
        val json = JSONObject(value)
        return NotificationPreferences(
            internal = json.optBoolean(INTERNAL_FIELD, true),
            closed = json.optBoolean(CLOSED_FIELD, true),
            open = json.optBoolean(OPEN_FIELD, true),
            production = json.optBoolean(PRODUCTION_FIELD, false),
        )
    }

    private fun storageError(throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Settings storage operation failed",
        cause = throwable,
    )

    companion object {
        private const val PRIVACY_LOCK = "privacy_lock"
        private const val PRIVACY_BACKGROUNDED_AT = "privacy_backgrounded_at"
        private const val ALLOW_CELLULAR_METADATA = "allow_cellular_metadata"
        private const val THEME_MODE = "theme_mode"
        private const val LEGACY_TESTING_NOTIFICATIONS = "testing_notifications"
        private const val INTERNAL_NOTIFICATIONS = "internal_notifications"
        private const val CLOSED_NOTIFICATIONS = "closed_notifications"
        private const val OPEN_NOTIFICATIONS = "open_notifications"
        private const val PRODUCTION_NOTIFICATIONS = "production_notifications"
        private const val APPLICATION_NOTIFICATIONS_PREFIX = "application_notifications:"
        private const val INTERNAL_FIELD = "internal"
        private const val CLOSED_FIELD = "closed"
        private const val OPEN_FIELD = "open"
        private const val PRODUCTION_FIELD = "production"
    }
}
