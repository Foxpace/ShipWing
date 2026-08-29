package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.BuildState
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.platform.security.StoredApkFileId
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey
import com.tomasrepcik.shipwing.platform.security.StoredApkFileMetadata
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppPackageEntity
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppBuildEntity
import com.tomasrepcik.shipwing.storeapps.googleplay.ApkTargetingDto
import com.tomasrepcik.shipwing.storeapps.googleplay.DeviceProfile
import com.tomasrepcik.shipwing.storeapps.googleplay.GooglePlayApkDto
import com.tomasrepcik.shipwing.storeapps.googleplay.GooglePlayApkSetDto
import com.tomasrepcik.shipwing.storeapps.googleplay.GooglePlayApksResponse
import com.tomasrepcik.shipwing.storeapps.googleplay.GooglePlayAssetPackSliceDto
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreAppPackage
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreApps
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreAppBuild
import com.tomasrepcik.shipwing.storeapps.googleplay.SdkDto
import com.tomasrepcik.shipwing.storeapps.googleplay.SdkTargetingDto
import com.tomasrepcik.shipwing.storeapps.googleplay.SplitApkVariantDto
import com.tomasrepcik.shipwing.storeapps.googleplay.TargetingInfoDto
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.downloads.verification.ApkMetadata
import com.tomasrepcik.shipwing.downloads.verification.ApkSetVerificationInput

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
