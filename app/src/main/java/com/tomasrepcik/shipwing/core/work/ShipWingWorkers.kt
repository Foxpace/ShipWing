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
import com.tomasrepcik.shipwing.feature.applications.domain.usecase.SyncCatalogUseCase
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import java.time.Duration
import java.util.concurrent.TimeUnit

class MetadataSyncWorker(
    context: Context,
    parameters: WorkerParameters,
    private val syncCatalog: SyncCatalogUseCase,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = when (val result = syncCatalog()) {
        is AppResult.Success -> if (result.value.failedAccountLabels.isEmpty()) Result.success() else Result.retry()
        is AppResult.Failure -> if (result.error.isRetryable) Result.retry() else Result.success()
    }
}

class LocalCleanupWorker(
    context: Context,
    parameters: WorkerParameters,
    private val downloads: DownloadRepository,
    private val history: HistoryRepository,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val downloadResult = downloads.cleanupExpired()
        val historyResult = history.cleanup()
        return if (downloadResult is AppResult.Success && historyResult is AppResult.Success) {
            Result.success()
        } else {
            Result.retry()
        }
    }
}

object WorkScheduler {
    fun schedule(context: Context) {
        val connected = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val sync = PeriodicWorkRequestBuilder<MetadataSyncWorker>(SYNC_HOURS, TimeUnit.HOURS)
            .setConstraints(connected)
            .setInitialDelay(Duration.ofHours(SYNC_HOURS))
            .build()
        val cleanup = PeriodicWorkRequestBuilder<LocalCleanupWorker>(CLEANUP_HOURS, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            SYNC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            sync,
        )
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            CLEANUP_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            cleanup,
        )
    }

    private const val SYNC_HOURS = 6L
    private const val CLEANUP_HOURS = 24L
    private const val SYNC_WORK = "shipwing.metadata.sync"
    private const val CLEANUP_WORK = "shipwing.local.cleanup"
}
