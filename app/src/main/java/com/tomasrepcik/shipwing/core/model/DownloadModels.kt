package com.tomasrepcik.shipwing.core.model

import java.time.Instant

enum class DownloadState { QUEUED, DOWNLOADING, DOWNLOADED, FAILED }

data class DownloadRecord(
    val id: String,
    val identity: AppIdentity,
    val applicationName: String,
    val track: String,
    val versionCode: Long,
    val state: DownloadState,
    val bytesDownloaded: Long,
    val totalBytes: Long?,
    val expiresAt: Instant?,
    val failureMessage: String?,
)
