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
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.BuildNavigationTarget
import com.tomasrepcik.shipwing.feature.notifications.domain.model.StoreAppBuildNotification
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.StoreAppBuildNotificationPublisher

class AndroidStoreAppBuildNotificationPublisher(context: Context) : StoreAppBuildNotificationPublisher {
    private val applicationContext = context.applicationContext

    override fun createChannel(): AppResult<Unit> = runCatching {
        applicationContext.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                applicationContext.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = applicationContext.getString(R.string.notification_channel_description)
            },
        )
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { cause -> AppResult.Failure(mapNotificationError(cause)) },
    )

    override fun publish(notification: StoreAppBuildNotification): AppResult<Unit> {
        if (!canPostNotifications()) return AppResult.Success(Unit)

        val contentIntentResult = createContentIntent(notification)
        if (contentIntentResult is AppResult.Failure) return contentIntentResult

        val notificationContentIntent = (contentIntentResult as AppResult.Success).value
        val androidNotification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(
                applicationContext.getString(
                    R.string.notification_title,
                    notification.storeAppName,
                    notification.accountLabel,
                ),
            )
            .setContentText(
                applicationContext.getString(
                    R.string.notification_build_content,
                    notification.track,
                    notification.releaseName,
                    notification.versionCode,
                ),
            )
            .setContentIntent(notificationContentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()

        return try {
            AppResult.Success(postNotification(notification.key.hashCode(), androidNotification))
        } catch (exception: SecurityException) {
            AppResult.Failure(mapNotificationError(exception, AppErrorCode.FORBIDDEN))
        }
    }

    private fun postNotification(notificationId: Int, notification: android.app.Notification) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
    }

    private fun createContentIntent(notification: StoreAppBuildNotification): AppResult<PendingIntent> {
        val launchIntent = applicationContext.packageManager
            .getLaunchIntentForPackage(applicationContext.packageName)
        if (launchIntent == null) {
            return AppResult.Failure(
                AppError(
                    code = AppErrorCode.NOT_FOUND,
                    diagnosticMessage = "ShipWing launch intent is unavailable",
                ),
            )
        }

        launchIntent.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(BuildNavigationTarget.ACCOUNT_ID_EXTRA, notification.storeAppPackageId.accountId.value)
            putExtra(BuildNavigationTarget.PACKAGE_NAME_EXTRA, notification.storeAppPackageId.packageName)
            putExtra(BuildNavigationTarget.VERSION_CODE_EXTRA, notification.versionCode)
        }

        return runCatching {
            PendingIntent.getActivity(
                applicationContext,
                notification.key.hashCode(),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }.fold(
            onSuccess = { pendingIntent -> AppResult.Success(pendingIntent) },
            onFailure = { cause -> AppResult.Failure(mapNotificationError(cause)) },
        )
    }

    private fun canPostNotifications(): Boolean {
        return hasNotificationPermission() &&
            NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
    }

    private fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun mapNotificationError(cause: Throwable, code: AppErrorCode = AppErrorCode.STORAGE) = AppError(
        code = code,
        diagnosticMessage = "New-build notification publishing failed",
        cause = cause,
    )

    private companion object {
        private const val CHANNEL_ID = "new_builds"
    }
}
