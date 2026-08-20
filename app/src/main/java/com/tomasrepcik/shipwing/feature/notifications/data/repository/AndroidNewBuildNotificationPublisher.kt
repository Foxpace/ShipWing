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
import com.tomasrepcik.shipwing.feature.notifications.domain.model.NewBuildNotification
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotificationPublisher

class AndroidNewBuildNotificationPublisher(context: Context) : NewBuildNotificationPublisher {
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
        onFailure = { cause -> AppResult.Failure(notificationError(cause)) },
    )

    override fun publish(notification: NewBuildNotification): AppResult<Unit> {
        if (!canPostNotifications()) return AppResult.Success(Unit)
        val androidNotification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(
                applicationContext.getString(
                    R.string.notification_title,
                    notification.applicationName,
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
            .setContentIntent(contentIntent(notification))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        return try {
            NotificationManagerCompat.from(applicationContext).notify(notification.key.hashCode(), androidNotification)
            AppResult.Success(Unit)
        } catch (exception: SecurityException) {
            AppResult.Failure(notificationError(exception, AppErrorCode.FORBIDDEN))
        }
    }

    private fun contentIntent(notification: NewBuildNotification): PendingIntent {
        val intent = requireNotNull(
            applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName),
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(BuildNavigationTarget.ACCOUNT_ID_EXTRA, notification.identity.accountId.value)
            putExtra(BuildNavigationTarget.PACKAGE_NAME_EXTRA, notification.identity.packageName)
            putExtra(BuildNavigationTarget.VERSION_CODE_EXTRA, notification.versionCode)
        }
        return PendingIntent.getActivity(
            applicationContext,
            notification.key.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun canPostNotifications(): Boolean {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionGranted && NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
    }

    private fun notificationError(cause: Throwable, code: AppErrorCode = AppErrorCode.STORAGE) = AppError(
        code = code,
        diagnosticMessage = "New-build notification publishing failed",
        cause = cause,
    )

    private companion object {
        private const val CHANNEL_ID = "new_builds"
    }
}
