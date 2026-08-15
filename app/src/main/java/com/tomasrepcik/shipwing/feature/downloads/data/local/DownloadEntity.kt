package com.tomasrepcik.shipwing.feature.downloads.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val packageName: String,
    val applicationName: String,
    val track: String,
    val versionCode: Long,
    val state: String,
    val bytesDownloaded: Long,
    val totalBytes: Long?,
    val encryptedFileName: String?,
    val expectedDigest: String?,
    val lastUsedAtEpochMillis: Long?,
    val failureMessage: String?,
)
