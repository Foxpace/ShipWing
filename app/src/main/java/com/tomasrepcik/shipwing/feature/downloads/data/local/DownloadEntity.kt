package com.tomasrepcik.shipwing.feature.downloads.data.local

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.DownloadState
import java.time.Duration
import java.time.Instant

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
    @ColumnInfo(name = "encryptedFileName")
    val artifactManifest: String?,
    val expectedDigest: String?,
    val lastUsedAtEpochMillis: Long?,
    val failureMessage: String?,
)

fun DownloadEntity.toDomain() = DownloadRecord(
    id = id,
    identity = AppIdentity(AccountId(accountId), packageName),
    applicationName = applicationName,
    track = track,
    versionCode = versionCode,
    state = DownloadState.valueOf(state),
    bytesDownloaded = bytesDownloaded,
    totalBytes = totalBytes,
    expiresAt = lastUsedAtEpochMillis?.let { lastUsed ->
        Instant.ofEpochMilli(lastUsed).plus(Duration.ofDays(DOWNLOAD_RETENTION_DAYS))
    },
    failureMessage = failureMessage,
)

private const val DOWNLOAD_RETENTION_DAYS = 14L
