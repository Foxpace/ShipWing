package com.tomasrepcik.shipwing.feature.downloads.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
@Suppress("TooManyFunctions")
interface DownloadedApkSetDao {
    @Query("SELECT * FROM downloaded_apk_sets ORDER BY versionCode DESC")
    fun observeAll(): Flow<List<DownloadedApkSetEntity>>

    @Query("SELECT * FROM downloaded_apk_sets WHERE downloadId = :downloadId")
    suspend fun downloadedApkSet(downloadId: String): DownloadedApkSetEntity?

    @Query("SELECT * FROM downloaded_apk_sets WHERE accountId = :accountId")
    suspend fun forAccount(accountId: String): List<DownloadedApkSetEntity>

    @Query(
        """
        SELECT versionCode FROM downloaded_apk_sets
        WHERE accountId = :accountId AND packageName = :packageName
        """,
    )
    fun observeDownloadedVersionCodes(accountId: String, packageName: String): Flow<List<Long>>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM downloaded_apk_sets
            WHERE accountId = :accountId AND packageName = :packageName AND versionCode = :versionCode
        )
        """,
    )
    suspend fun hasDownloadedApkSet(accountId: String, packageName: String, versionCode: Long): Boolean

    @Query("SELECT * FROM downloaded_apk_sets WHERE lastUsedAtEpochMillis < :cutoffEpochMillis")
    suspend fun expired(cutoffEpochMillis: Long): List<DownloadedApkSetEntity>

    @Query("SELECT COALESCE(SUM(storedBytes), 0) FROM downloaded_apk_sets")
    fun observeStorageBytes(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(downloadedApkSet: DownloadedApkSetEntity)

    @Query("UPDATE downloaded_apk_sets SET lastUsedAtEpochMillis = :usedAt WHERE downloadId = :downloadId")
    suspend fun markUsed(downloadId: String, usedAt: Long)

    @Query("DELETE FROM downloaded_apk_sets WHERE downloadId = :downloadId")
    suspend fun delete(downloadId: String)

    @Query("DELETE FROM downloaded_apk_sets WHERE accountId = :accountId")
    suspend fun deleteForAccount(accountId: String)

    @Query("DELETE FROM downloaded_apk_sets WHERE lastUsedAtEpochMillis < :cutoffEpochMillis")
    suspend fun deleteExpired(cutoffEpochMillis: Long)

    @Query("DELETE FROM downloaded_apk_sets")
    suspend fun deleteAll()
}
