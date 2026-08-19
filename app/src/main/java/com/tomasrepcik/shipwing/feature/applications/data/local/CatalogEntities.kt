package com.tomasrepcik.shipwing.feature.applications.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import java.time.Instant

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

fun ApplicationEntity.toDomain(accountLabel: String) = ApplicationSummary(
    identity = AppIdentity(AccountId(accountId), packageName),
    name = displayName,
    accountLabel = accountLabel,
    isFavorite = isFavorite,
    installedVersionCode = installedVersionCode,
    latestVersionCode = latestVersionCode,
    lastUpdatedAt = lastUpdatedAtEpochMillis?.let(Instant::ofEpochMilli),
)

fun ReleaseEntity.toDomain(accountLabel: String, applicationName: String) = ReleaseBuild(
    identity = AppIdentity(AccountId(accountId), packageName),
    accountLabel = accountLabel,
    applicationName = applicationName,
    track = track,
    trackType = TrackType.valueOf(trackType),
    releaseName = releaseName,
    versionCode = versionCode,
    lifecycleStatus = lifecycleStatus,
    state = BuildState.valueOf(compatibilityState),
    compatibilityExplanation = compatibilityExplanation,
    releaseNotes = releaseNotes.ifBlank { "No release notes provided" },
    downloadSizeBytes = downloadSizeBytes,
    artifactUrls = ArtifactUrlManifest.decode(artifactManifest).urls,
    discoveredAt = Instant.ofEpochMilli(discoveredAtEpochMillis),
    expectedCertificateSha256 = certificateSha256Hash,
)
