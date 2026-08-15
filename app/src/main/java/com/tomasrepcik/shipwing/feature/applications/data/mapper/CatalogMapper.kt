package com.tomasrepcik.shipwing.feature.applications.data.mapper

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.applications.data.local.ApplicationEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.ReleaseEntity
import java.time.Instant
import org.json.JSONArray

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
    artifactUrls = artifactManifest.toStringList(),
    discoveredAt = Instant.ofEpochMilli(discoveredAtEpochMillis),
    expectedCertificateSha256 = certificateSha256Hash,
)

private fun String?.toStringList(): List<String> {
    if (isNullOrBlank()) return emptyList()
    val array = JSONArray(this)
    return List(array.length(), array::getString)
}
