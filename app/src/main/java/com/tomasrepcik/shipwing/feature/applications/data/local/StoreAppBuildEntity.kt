package com.tomasrepcik.shipwing.feature.applications.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.core.model.TrackType
import java.time.Instant
import kotlinx.serialization.json.Json

@Entity(
    tableName = "store_app_builds",
    primaryKeys = ["accountId", "packageName", "track", "versionCode"],
    foreignKeys = [
        ForeignKey(
            entity = StoreAppPackageEntity::class,
            parentColumns = ["accountId", "packageName"],
            childColumns = ["accountId", "packageName"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class StoreAppBuildEntity(
    val accountId: String,
    val packageName: String,
    val track: String,
    val trackType: String,
    val releaseName: String,
    val versionCode: Long,
    val lifecycleStatus: String,
    val buildState: String,
    val stateExplanation: String?,
    val releaseNotes: String,
    val downloadSizeBytes: Long?,
    val apkDownloadUrlsJson: String?,
    val discoveredAtEpochMillis: Long,
    val expectedCertificateSha256: String?,
)

fun StoreAppBuildEntity.toDomain(accountLabel: String, storeAppName: String) = StoreAppBuild(
    storeAppPackageId = StoreAppPackageId(AccountId(accountId), packageName),
    accountLabel = accountLabel,
    storeAppName = storeAppName,
    track = track,
    trackType = TrackType.valueOf(trackType),
    releaseName = releaseName,
    versionCode = versionCode,
    lifecycleStatus = lifecycleStatus,
    buildState = BuildState.valueOf(buildState),
    compatibilityExplanation = stateExplanation,
    releaseNotes = releaseNotes,
    downloadSizeBytes = downloadSizeBytes,
    apkDownloadUrls = decodeApkDownloadUrls(apkDownloadUrlsJson),
    discoveredAt = Instant.ofEpochMilli(discoveredAtEpochMillis),
    expectedCertificateSha256 = this.expectedCertificateSha256,
)

internal fun encodeApkDownloadUrls(apkDownloadUrls: List<String>): String =
    Json.encodeToString(apkDownloadUrls)

private fun decodeApkDownloadUrls(encodedApkDownloadUrls: String?): List<String> =
    if (encodedApkDownloadUrls.isNullOrBlank()) {
        emptyList()
    } else {
        Json.decodeFromString(encodedApkDownloadUrls)
    }
