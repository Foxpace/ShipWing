package com.tomasrepcik.shipwing.downloads

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.downloads.ApkSetDownload
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import kotlinx.coroutines.flow.Flow

interface DownloadRepository {
    fun observeDownloads(): Flow<AppResult<List<ApkSetDownload>>>
    fun observeStorageBytes(): Flow<Long>
    suspend fun downloadBuild(build: StoreAppBuild, cellularApproved: Boolean): AppResult<String>
    suspend fun downloadedApkSet(downloadId: String): AppResult<DownloadedApkSet?>
    suspend fun markInstalled(downloadId: String): AppResult<Unit>
    suspend fun markNotInstallable(
        downloadId: String,
        error: AppError,
    ): AppResult<Unit>
    suspend fun cancel(downloadId: String): AppResult<Unit>
    suspend fun delete(downloadId: String): AppResult<Unit>
    suspend fun cancelDownloadsForAccount(accountId: AccountId): AppResult<Unit>
    suspend fun cleanupExpired(): AppResult<Unit>
    suspend fun eraseAll(): AppResult<Unit>
}
