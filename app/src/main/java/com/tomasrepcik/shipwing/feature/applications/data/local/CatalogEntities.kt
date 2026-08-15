package com.tomasrepcik.shipwing.feature.applications.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity

@Entity(
    tableName = "applications",
    primaryKeys = ["accountId", "packageName"],
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ApplicationEntity(
    val accountId: String,
    val packageName: String,
    val displayName: String,
    val isFavorite: Boolean,
    val installedVersionCode: Long?,
    val latestVersionCode: Long?,
    val lastUpdatedAtEpochMillis: Long?,
    val baselineEstablished: Boolean,
)

@Entity(
    tableName = "releases",
    primaryKeys = ["accountId", "packageName", "track", "versionCode"],
    foreignKeys = [
        ForeignKey(
            entity = ApplicationEntity::class,
            parentColumns = ["accountId", "packageName"],
            childColumns = ["accountId", "packageName"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ReleaseEntity(
    val accountId: String,
    val packageName: String,
    val track: String,
    val trackType: String,
    val releaseName: String,
    val versionCode: Long,
    val lifecycleStatus: String,
    val compatibilityState: String,
    val compatibilityExplanation: String?,
    val releaseNotes: String,
    val downloadSizeBytes: Long?,
    val artifactManifest: String?,
    val discoveredAtEpochMillis: Long,
    val certificateSha256Hash: String?,
)
