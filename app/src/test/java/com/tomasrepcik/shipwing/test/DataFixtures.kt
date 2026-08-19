package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.DownloadState
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.security.model.ArtifactId
import com.tomasrepcik.shipwing.core.security.model.ArtifactKey
import com.tomasrepcik.shipwing.core.security.model.ArtifactMetadata
import com.tomasrepcik.shipwing.feature.applications.data.local.ApplicationEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.ReleaseEntity
import com.tomasrepcik.shipwing.feature.applications.data.remote.ApkTargetingDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.DeviceProfile
import com.tomasrepcik.shipwing.feature.applications.data.remote.GeneratedApkDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.GeneratedAssetPackSliceDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.GeneratedApksForKeyDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.GeneratedApksResponse
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteApplication
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteCatalog
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteRelease
import com.tomasrepcik.shipwing.feature.applications.data.remote.SdkDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.SdkTargetingDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.SplitApkVariantDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.TargetingInfoDto
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import com.tomasrepcik.shipwing.feature.downloads.data.repository.ApkVerificationContext
import com.tomasrepcik.shipwing.feature.downloads.data.repository.VerifiedApk

internal object DataFixtures {
    val accountId = TestFixtures.accountId.value
    val packageName = TestFixtures.identity.packageName
    const val track = "Internal"
    const val versionCode = 42L
    const val artifactId = "00000000-0000-0000-0000-000000000001"

    fun artifactMetadata() = ArtifactMetadata(accountId, packageName, versionCode, "digest")

    fun deviceProfile() = DeviceProfile(
        sdkVersion = 35,
        supportedAbis = listOf("arm64-v8a"),
        densityDpi = 480,
    )

    fun artifactKey(id: String = artifactId) = ArtifactKey(ArtifactId(id), artifactMetadata())

    fun downloadEntity(
        artifactManifest: String? = null,
        expectedDigest: String? = "digest",
    ) = DownloadEntity(
        id = "download",
        accountId = accountId,
        packageName = packageName,
        applicationName = "Example",
        track = track,
        versionCode = versionCode,
        state = DownloadState.DOWNLOADED.name,
        bytesDownloaded = 100,
        totalBytes = 100,
        artifactManifest = artifactManifest,
        expectedDigest = expectedDigest,
        lastUsedAtEpochMillis = 0,
        failureMessage = null,
    )

    fun verifiedApk(
        packageName: String = this.packageName,
        versionCode: Long = this.versionCode,
        minSdk: Int = 21,
        splitName: String? = null,
        requiredSplits: Set<String> = emptySet(),
    ) = VerifiedApk(
        packageName = packageName,
        versionCode = versionCode,
        minSdk = minSdk,
        splitName = splitName,
        requiredSplits = requiredSplits,
        isFeatureSplit = false,
        configForSplit = null,
        signerDigests = emptySet(),
        lineageDigests = emptySet(),
    )

    fun verificationContext(apks: List<VerifiedApk>) = ApkVerificationContext(
        download = downloadEntity(),
        apks = apks,
        sdkVersion = 35,
        deviceAbis = setOf("arm64-v8a"),
    )

    fun remoteCatalog() = RemoteCatalog(
        applications = listOf(RemoteApplication(packageName, "Example")),
        releases = listOf(remoteRelease()),
    )

    fun remoteRelease() = RemoteRelease(
        packageName = packageName,
        track = track,
        trackType = TrackType.INTERNAL,
        releaseName = "42",
        versionCode = versionCode,
        lifecycleStatus = "serving",
        releaseNotes = "Notes",
    )

    fun applicationEntity(
        favorite: Boolean = false,
        latestVersionCode: Long? = versionCode,
    ) = ApplicationEntity(
        accountId = accountId,
        packageName = packageName,
        displayName = "Example",
        isFavorite = favorite,
        installedVersionCode = null,
        latestVersionCode = latestVersionCode,
        lastUpdatedAtEpochMillis = 0,
        baselineEstablished = true,
    )

    fun releaseEntity(
        discoveredAt: Long = 0,
        certificate: String? = null,
    ) = ReleaseEntity(
        accountId = accountId,
        packageName = packageName,
        track = track,
        trackType = TrackType.INTERNAL.name,
        releaseName = "42",
        versionCode = versionCode,
        lifecycleStatus = "serving",
        compatibilityState = BuildState.AVAILABLE.name,
        compatibilityExplanation = null,
        releaseNotes = "Notes",
        downloadSizeBytes = null,
        artifactManifest = null,
        discoveredAtEpochMillis = discoveredAt,
        certificateSha256Hash = certificate,
    )

    fun generatedApk(
        downloadId: String,
        variant: Int? = null,
        module: String? = "base",
    ) = GeneratedApkDto(downloadId = downloadId, moduleName = module, variantId = variant)

    fun generatedVariant(number: Int, minimumSdk: Int) = SplitApkVariantDto(
        targeting = ApkTargetingDto(sdkVersionTargeting = SdkTargetingDto(listOf(SdkDto(minimumSdk)))),
        variantNumber = number,
    )

    fun generatedResponse(
        splits: List<GeneratedApkDto> = emptyList(),
        universal: GeneratedApkDto? = null,
        assetSlices: List<GeneratedAssetPackSliceDto> = emptyList(),
        variants: List<SplitApkVariantDto> = emptyList(),
        certificate: String? = null,
    ) = GeneratedApksResponse(
        generatedApksPerSigningKey = listOf(
            GeneratedApksForKeyDto(
                certificateSha256Hash = certificate,
                generatedSplitApks = splits,
                generatedUniversalApk = universal,
                generatedAssetPackSlices = assetSlices,
                targetingInfo = TargetingInfoDto(variants),
            ),
        ),
    )
}
