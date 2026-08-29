package com.tomasrepcik.shipwing.core.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.Constraints
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.applications.domain.usecase.RefreshStoreAppsUseCase
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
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
        val expiredDownloadCleanupResult = downloadRepository.cleanupExpired()
        val historyCleanupResult = historyRepository.cleanup()

        return if (
            expiredDownloadCleanupResult is AppResult.Success &&
            historyCleanupResult is AppResult.Success
        ) {
            Result.success()
        } else {
            Result.retry()
        }
    }
}

object WorkScheduler {
    fun schedule(context: Context) {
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

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            REFRESH_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            metadataRefreshWorkRequest,
        )

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            CLEANUP_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            localCleanupWorkRequest,
        )
    }

    private const val REFRESH_HOURS = 6L
    private const val CLEANUP_HOURS = 24L
    private const val REFRESH_WORK = "shipwing.metadata.refresh"
    private const val CLEANUP_WORK = "shipwing.local.cleanup"
}
