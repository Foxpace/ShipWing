package com.tomasrepcik.shipwing.platform

import com.tomasrepcik.shipwing.platform.AppLogger as l
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.history.HistoryRepository
import com.tomasrepcik.shipwing.storeapps.refresh.RefreshStoreAppsUseCase
import java.time.Duration
import java.util.concurrent.TimeUnit

class MetadataRefreshWorker(
    context: Context,
    parameters: WorkerParameters,
    private val refreshStoreAppsUseCase: RefreshStoreAppsUseCase,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        refreshStoreAppsUseCase()
        return Result.success()
    }
}

class LocalCleanupWorker(
    context: Context,
    parameters: WorkerParameters,
    private val downloadRepository: DownloadRepository,
    private val historyRepository: HistoryRepository,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        l.d("Cleaning up expired downloads and installation history.")
        val expiredDownloadCleanupResult = downloadRepository.cleanupExpired().recordFailure("cleanupDownloads")
        val historyCleanupResult = historyRepository.cleanup().recordFailure("cleanupHistory")

        return if (
            expiredDownloadCleanupResult is AppResult.Success &&
            historyCleanupResult is AppResult.Success
        ) {
            l.i("Local cleanup completed.")
            Result.success()
        } else {
            Result.retry()
        }
    }
}

object WorkScheduler {
    suspend fun schedule(context: Context) {
        val connectedNetworkConstraint = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val metadataRefreshWorkRequest =
            PeriodicWorkRequestBuilder<MetadataRefreshWorker>(REFRESH_HOURS, TimeUnit.HOURS)
            .setConstraints(connectedNetworkConstraint)
            .setInitialDelay(Duration.ofHours(REFRESH_HOURS))
            .build()

        val localCleanupWorkRequest = PeriodicWorkRequestBuilder<LocalCleanupWorker>(
            CLEANUP_HOURS,
            TimeUnit.HOURS,
        ).build()

        schedule(context, REFRESH_WORK, metadataRefreshWorkRequest, "scheduleMetadataRefresh")
        schedule(context, CLEANUP_WORK, localCleanupWorkRequest, "scheduleCleanup")
    }

    private suspend fun schedule(context: Context, name: String, request: PeriodicWorkRequest, operation: String) {
        val error = AppError(AppErrorCode.STORAGE, "Could not schedule periodic work")
        runSuspendAsAppResult(error) {
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.UPDATE, request)
                .await()
        }.recordFailure(operation)
    }

    private const val REFRESH_HOURS = 6L
    private const val CLEANUP_HOURS = 24L
    private const val REFRESH_WORK = "shipwing.metadata.refresh"
    private const val CLEANUP_WORK = "shipwing.local.cleanup"
}
