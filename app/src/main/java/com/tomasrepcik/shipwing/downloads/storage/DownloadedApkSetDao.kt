package com.tomasrepcik.shipwing.downloads.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadedApkSetDao : ApkSetRemovalQueries {
    @Query("SELECT * FROM downloaded_apk_sets ORDER BY versionCode DESC")
    fun observeAll(): Flow<List<DownloadedApkSetEntity>>

    @Query(
        """
        SELECT track, versionCode FROM downloaded_apk_sets
        WHERE accountId = :accountId AND packageName = :packageName
        """,
    )
    fun observeDownloadedBuilds(accountId: String, packageName: String): Flow<List<DownloadedBuild>>

    @Query("SELECT COALESCE(SUM(storedBytes), 0) FROM downloaded_apk_sets")
    fun observeStorageBytes(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(downloadedApkSet: DownloadedApkSetEntity)

    @Query("UPDATE downloaded_apk_sets SET rejected = 1 WHERE downloadId = :downloadId")
    suspend fun reject(downloadId: String)

    @Query("UPDATE downloaded_apk_sets SET lastUsedAtEpochMillis = :usedAt WHERE downloadId = :downloadId")
    suspend fun markUsed(downloadId: String, usedAt: Long): Int
}

interface ApkSetRemovalQueries {
    @Query("SELECT * FROM downloaded_apk_sets WHERE downloadId = :downloadId")
    suspend fun downloadedApkSet(downloadId: String): DownloadedApkSetEntity?

    @Query("SELECT * FROM downloaded_apk_sets WHERE accountId = :accountId")
    suspend fun forAccount(accountId: String): List<DownloadedApkSetEntity>

    @Query("SELECT * FROM downloaded_apk_sets WHERE lastUsedAtEpochMillis < :cutoffEpochMillis")
    suspend fun expired(cutoffEpochMillis: Long): List<DownloadedApkSetEntity>

    @Query("DELETE FROM downloaded_apk_sets WHERE downloadId = :downloadId")
    suspend fun delete(downloadId: String)

    @Query("DELETE FROM downloaded_apk_sets WHERE accountId = :accountId")
    suspend fun deleteForAccount(accountId: String)

    @Query("""
        DELETE FROM downloaded_apk_sets
        WHERE downloadId = :downloadId AND lastUsedAtEpochMillis < :cutoffEpochMillis
            AND storedApkFileIdsJson = :expectedFileIds
    """)
    suspend fun deleteIfExpired(downloadId: String, cutoffEpochMillis: Long, expectedFileIds: String): Int

    @Query("DELETE FROM downloaded_apk_sets")
    suspend fun deleteAll()
}

data class DownloadedBuild(val track: String, val versionCode: Long)
