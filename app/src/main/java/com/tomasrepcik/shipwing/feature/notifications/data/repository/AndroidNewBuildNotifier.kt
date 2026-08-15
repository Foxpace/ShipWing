package com.tomasrepcik.shipwing.feature.notifications.data.repository

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.BuildNavigationTarget
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.applications.data.local.ApplicationEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.applications.data.local.ReleaseEntity
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotifier
import com.tomasrepcik.shipwing.feature.settings.data.local.PreferenceDao
import com.tomasrepcik.shipwing.feature.settings.data.local.PreferenceEntity
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@Suppress("LongParameterList")
class AndroidNewBuildNotifier(
    context: Context,
    private val catalogDao: CatalogDao,
    private val accountDao: AccountDao,
    private val preferenceDao: PreferenceDao,
    private val settings: SettingsRepository,
    private val dispatchers: DispatchersProvider,
) : NewBuildNotifier {
    private val applicationContext = context.applicationContext

    override suspend fun notifyNewBuilds(releases: List<ReleaseKey>): AppResult<Unit> =
        withContext(dispatchers.io) {
            suspendAppResultOf(::notificationError) {
                createChannel()
                releases.distinct().forEach { key -> process(key) }
            }
        }

    private suspend fun process(key: ReleaseKey) {
        val sentKey = key.sentPreferenceKey()
        if (preferenceDao.all().any { preference -> preference.key == sentKey }) return
        val release = catalogDao.release(
            key.accountId.value,
            key.packageName,
            key.track,
            key.versionCode,
        )
        val application = catalogDao.application(key.accountId.value, key.packageName)
        val account = accountDao.account(key.accountId.value)
        if (release != null && application != null && account != null && shouldNotify(key, release)) {
            post(key, release, application, account.label)
        }
        preferenceDao.upsert(PreferenceEntity(sentKey, true.toString()))
    }

    private suspend fun shouldNotify(key: ReleaseKey, release: ReleaseEntity): Boolean {
        val identity = AppIdentity(key.accountId, key.packageName)
        val effective = when (val result = settings.observeApplicationNotifications(identity).first()) {
            is AppResult.Success -> result.value.rules
            is AppResult.Failure -> return false
        }
        val trackType = runCatching { TrackType.valueOf(release.trackType) }.getOrNull() ?: return false
        return effective.enabledFor(trackType)
    }

    private fun post(
        key: ReleaseKey,
        release: ReleaseEntity,
        application: ApplicationEntity,
        accountLabel: String,
    ) {
        if (!canPostNotifications()) return
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("${application.displayName} · $accountLabel")
            .setContentText("${release.track} · ${release.releaseName} · version ${release.versionCode}")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "${application.displayName} ($accountLabel) has a new ${release.track} build: " +
                        "${release.releaseName}, version ${release.versionCode}.",
                ),
            )
            .setContentIntent(contentIntent(key))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        try {
            NotificationManagerCompat.from(applicationContext).notify(key.notificationId(), notification)
        } catch (exception: SecurityException) {
            throw NotificationPermissionException(exception)
        }
    }

    private fun contentIntent(key: ReleaseKey): PendingIntent {
        val intent = requireNotNull(
            applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName),
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(BuildNavigationTarget.ACCOUNT_ID_EXTRA, key.accountId.value)
            putExtra(BuildNavigationTarget.PACKAGE_NAME_EXTRA, key.packageName)
            putExtra(BuildNavigationTarget.VERSION_CODE_EXTRA, key.versionCode)
        }
        return PendingIntent.getActivity(
            applicationContext,
            key.notificationId(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createChannel() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "New Google Play builds",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "New builds discovered on enabled Google Play tracks"
            },
        )
    }

    private fun canPostNotifications(): Boolean {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionGranted && NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
    }

    private fun ReleaseKey.sentPreferenceKey(): String =
        "$SENT_PREFIX${accountId.value}|$packageName|$track|$versionCode"

    private fun ReleaseKey.notificationId(): Int = sentPreferenceKey().hashCode()

    private fun notificationError(throwable: Throwable) = AppError(
        code = if (throwable is NotificationPermissionException) {
            AppErrorCode.FORBIDDEN
        } else {
            AppErrorCode.STORAGE
        },
        diagnosticMessage = "New-build notification processing failed",
        cause = throwable,
    )

    private class NotificationPermissionException(cause: SecurityException) :
        IllegalStateException("Notification permission changed while posting", cause)

    private companion object {
        private const val CHANNEL_ID = "new_builds"
        private const val SENT_PREFIX = "notification_sent:"
    }
}
