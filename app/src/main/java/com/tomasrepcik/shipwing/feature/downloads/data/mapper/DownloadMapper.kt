package com.tomasrepcik.shipwing.feature.downloads.data.mapper

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.DownloadState
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import java.time.Duration
import java.time.Instant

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
        Instant.ofEpochMilli(lastUsed).plus(Duration.ofDays(RETENTION_DAYS))
    },
    failureMessage = failureMessage,
)

private const val RETENTION_DAYS = 14L
