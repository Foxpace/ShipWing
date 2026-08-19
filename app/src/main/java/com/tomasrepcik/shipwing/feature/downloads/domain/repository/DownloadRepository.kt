package com.tomasrepcik.shipwing.feature.downloads.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import kotlinx.coroutines.flow.Flow

interface DownloadRepository {
    fun observeDownloads(): Flow<AppResult<List<DownloadRecord>>>
    fun observeStorageBytes(): Flow<Long>
    suspend fun enqueueBuildDownload(build: ReleaseBuild, cellularApproved: Boolean): AppResult<String>
    suspend fun delete(downloadId: String): AppResult<Unit>
    suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit>
    suspend fun cleanupExpired(): AppResult<Unit>
    suspend fun eraseAll(): AppResult<Unit>
}
