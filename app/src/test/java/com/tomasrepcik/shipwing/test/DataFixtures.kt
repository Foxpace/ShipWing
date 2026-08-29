package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileId
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileKey
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileMetadata
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppPackageEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppBuildEntity
import com.tomasrepcik.shipwing.feature.applications.data.remote.ApkTargetingDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.DeviceProfile
import com.tomasrepcik.shipwing.feature.applications.data.remote.GooglePlayApkDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.GooglePlayApkSetDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.GooglePlayApksResponse
import com.tomasrepcik.shipwing.feature.applications.data.remote.GooglePlayAssetPackSliceDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteStoreAppPackage
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteStoreApps
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteStoreAppBuild
import com.tomasrepcik.shipwing.feature.applications.data.remote.SdkDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.SdkTargetingDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.SplitApkVariantDto
import com.tomasrepcik.shipwing.feature.applications.data.remote.TargetingInfoDto
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.feature.downloads.data.repository.ApkMetadata
import com.tomasrepcik.shipwing.feature.downloads.data.repository.ApkSetVerificationInput

internal object DataFixtures {
    val accountId = TestFixtures.accountId.value
    val packageName = TestFixtures.storeAppPackageId.packageName
    const val track = "Internal"
    const val versionCode = 42L
    const val storedApkFileId = "00000000-0000-0000-0000-000000000001"

    fun storedApkFileMetadata() = StoredApkFileMetadata(accountId, packageName, versionCode, "digest")

    fun deviceProfile() = DeviceProfile(
        sdkVersion = 35,
        supportedAbis = listOf("arm64-v8a"),
        densityDpi = 480,
    )

    fun storedApkFileKey(id: String = storedApkFileId): StoredApkFileKey {
        val storedApkFileIdResult = StoredApkFileId.parse(id) as AppResult.Success
        return StoredApkFileKey(storedApkFileIdResult.value, storedApkFileMetadata())
    }

    fun downloadedApkSetEntity(
        storedApkFileIdsJson: String = "[]",
        expectedCertificateSha256: String? = "digest",
    ) = DownloadedApkSetEntity(
        downloadId = "download",
        accountId = accountId,
        packageName = packageName,
        storeAppName = "Example",
        track = track,
        versionCode = versionCode,
        storedBytes = 100,
        storedApkFileIdsJson = storedApkFileIdsJson,
        expectedCertificateSha256 = expectedCertificateSha256,
        lastUsedAtEpochMillis = 0,
    )

    fun apkMetadata(
        packageName: String = this.packageName,
        versionCode: Long = this.versionCode,
        minSdk: Int = 21,
        splitName: String? = null,
        requiredSplits: Set<String> = emptySet(),
    ) = ApkMetadata(
        packageName = packageName,
        versionCode = versionCode,
        minSdk = minSdk,
        splitName = splitName,
        requiredSplits = requiredSplits,
        isFeatureSplit = false,
        configForSplit = null,
        signingCertificateDigests = emptySet(),
        signingLineageDigests = emptySet(),
    )

    fun verificationInput(apks: List<ApkMetadata>) = ApkSetVerificationInput(
        expectedApkSet = TestFixtures.downloadedApkSet(),
        inspectedApks = apks,
        deviceSdkVersion = 35,
        deviceAbis = setOf("arm64-v8a"),
    )

    fun remoteStoreApps() = RemoteStoreApps(
        storeAppPackages = listOf(RemoteStoreAppPackage(packageName, "Example")),
        storeAppBuilds = listOf(remoteRelease()),
    )

    fun remoteRelease() = RemoteStoreAppBuild(
        packageName = packageName,
        track = track,
        trackType = TrackType.INTERNAL,
        releaseName = "42",
        versionCode = versionCode,
        lifecycleStatus = "serving",
        releaseNotes = "Notes",
    )

    fun storeAppPackageEntity(
        favorite: Boolean = false,
        latestVersionCode: Long? = versionCode,
    ) = StoreAppPackageEntity(
        accountId = accountId,
        packageName = packageName,
        storeAppName = "Example",
        isFavorite = favorite,
        installedVersionCode = null,
        latestVersionCode = latestVersionCode,
        lastUpdatedAtEpochMillis = 0,
        hasNotificationBaseline = true,
    )

    fun storeAppBuildEntity(
        discoveredAt: Long = 0,
        certificate: String? = null,
    ) = StoreAppBuildEntity(
        accountId = accountId,
        packageName = packageName,
        track = track,
        trackType = TrackType.INTERNAL.name,
        releaseName = "42",
        versionCode = versionCode,
        lifecycleStatus = "serving",
        buildState = BuildState.AVAILABLE.name,
        stateExplanation = null,
        releaseNotes = "Notes",
        downloadSizeBytes = null,
        apkDownloadUrlsJson = null,
        discoveredAtEpochMillis = discoveredAt,
        expectedCertificateSha256 = certificate,
    )

    fun googlePlayApk(
        downloadId: String,
        variant: Int? = null,
        module: String? = "base",
    ) = GooglePlayApkDto(downloadId = downloadId, moduleName = module, variantId = variant)

    fun googlePlayVariant(number: Int, minimumSdk: Int) = SplitApkVariantDto(
        targeting = ApkTargetingDto(sdkVersionTargeting = SdkTargetingDto(listOf(SdkDto(minimumSdk)))),
        variantNumber = number,
    )

    fun googlePlayApksResponse(
        splitApks: List<GooglePlayApkDto> = emptyList(),
        universalApk: GooglePlayApkDto? = null,
        assetPackSlices: List<GooglePlayAssetPackSliceDto> = emptyList(),
        variants: List<SplitApkVariantDto> = emptyList(),
        certificate: String? = null,
    ) = GooglePlayApksResponse(
        apkSetsBySigningKey = listOf(
            GooglePlayApkSetDto(
                certificateSha256Hash = certificate,
                splitApks = splitApks,
                universalApk = universalApk,
                assetPackSlices = assetPackSlices,
                targetingInfo = TargetingInfoDto(variants),
            ),
        ),
    )
}
