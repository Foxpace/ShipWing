package com.tomasrepcik.shipwing.feature.applications.data.remote

import android.util.DisplayMetrics
import com.google.gson.annotations.SerializedName
import com.tomasrepcik.shipwing.core.model.TrackType
import java.util.Locale

data class ReportingAppsResponse(
    val apps: List<ReportingApp> = emptyList(),
    val nextPageToken: String? = null,
)

data class ReportingApp(
    val packageName: String,
    val displayName: String? = null,
)

data class ReleaseFilterOptionsResponse(
    val tracks: List<ReportingTrackDto> = emptyList(),
)

data class ReportingTrackDto(
    val displayName: String,
    val type: String,
    val servingReleases: List<ReportingReleaseDto> = emptyList(),
)

data class ReportingReleaseDto(
    val displayName: String? = null,
    val versionCodes: List<String> = emptyList(),
)

data class GooglePlayApksResponse(
    @SerializedName("generatedApks")
    val apkSetsBySigningKey: List<GooglePlayApkSetDto> = emptyList(),
)

data class GooglePlayApkSetDto(
    val certificateSha256Hash: String? = null,
    @SerializedName("generatedSplitApks")
    val splitApks: List<GooglePlayApkDto> = emptyList(),
    @SerializedName("generatedStandaloneApks")
    val standaloneApks: List<GooglePlayApkDto> = emptyList(),
    @SerializedName("generatedUniversalApk")
    val universalApk: GooglePlayApkDto? = null,
    @SerializedName("generatedAssetPackSlices")
    val assetPackSlices: List<GooglePlayAssetPackSliceDto> = emptyList(),
    val targetingInfo: TargetingInfoDto? = null,
)

data class GooglePlayApkDto(
    val downloadId: String,
    val moduleName: String? = null,
    val splitId: String? = null,
    val variantId: Int? = null,
)

data class GooglePlayAssetPackSliceDto(
    val downloadId: String,
    val moduleName: String,
    val sliceId: String,
)

data class TargetingInfoDto(
    val variant: List<SplitApkVariantDto> = emptyList(),
)

data class SplitApkVariantDto(
    val targeting: ApkTargetingDto? = null,
    val variantNumber: Int,
)

data class ApkTargetingDto(
    val abiTargeting: AbiTargetingDto? = null,
    val screenDensityTargeting: DensityTargetingDto? = null,
    val sdkVersionTargeting: SdkTargetingDto? = null,
)

data class AbiTargetingDto(val value: List<AbiDto> = emptyList())

data class AbiDto(val alias: String? = null)

data class DensityTargetingDto(val value: List<DensityDto> = emptyList())

data class DensityDto(
    val densityAlias: String? = null,
    @SerializedName("densityDpi") val density: Int? = null,
)

data class SdkTargetingDto(val value: List<SdkDto> = emptyList())

data class SdkDto(val min: Int? = null)

internal fun ReportingApp.toRemote(): RemoteStoreAppPackage = RemoteStoreAppPackage(
    packageName = packageName,
    displayName = displayName?.takeIf(String::isNotBlank) ?: packageName,
)

internal fun ReportingReleaseDto.toRemote(packageName: String, track: ReportingTrackDto): List<RemoteStoreAppBuild> =
    versionCodes.mapNotNull { versionCode ->
        versionCode.toLongOrNull()?.let { parsedVersion ->
            RemoteStoreAppBuild(
                packageName = packageName,
                track = track.displayName,
                trackType = track.toTrackType(),
                releaseName = displayName?.takeIf(String::isNotBlank) ?: "Version $parsedVersion",
                versionCode = parsedVersion,
                lifecycleStatus = "serving",
                releaseNotes = "",
            )
        }
    }

internal fun ReportingTrackDto.toTrackType(): TrackType = when {
    type.contains("production", ignoreCase = true) -> TrackType.PRODUCTION
    type.contains("open", ignoreCase = true) -> TrackType.OPEN
    type.contains("internal", ignoreCase = true) -> TrackType.INTERNAL
    else -> TrackType.CLOSED
}

internal fun ApkTargetingDto?.isCompatible(device: DeviceProfile): Boolean {
    if (this == null) return true
    val minimumSdk = sdkVersionTargeting?.value?.firstOrNull()?.min
    val aliases = abiTargeting?.value.orEmpty().mapNotNull(AbiDto::alias)
    val densities = screenDensityTargeting?.value.orEmpty().mapNotNull(DensityDto::targetDensity)
    val sdkMatches = minimumSdk == null || device.sdkVersion >= minimumSdk
    val abiMatches = aliases.isEmpty() || aliases.any { alias -> device.supportsAbi(alias) }
    val densityMatches = densities.isEmpty() || device.densityDpi in densities
    return sdkMatches && abiMatches && densityMatches
}

private fun DeviceProfile.supportsAbi(alias: String): Boolean {
    val normalized = alias.lowercase(Locale.ROOT).replace("_", "-")
    return supportedAbis.any { abi ->
        val supported = abi.lowercase(Locale.ROOT)
        normalized.contains(supported) || supported.contains(normalized)
    }
}

private fun DensityDto.targetDensity(): Int? = density ?: when (densityAlias) {
    "LDPI" -> DisplayMetrics.DENSITY_LOW
    "MDPI" -> DisplayMetrics.DENSITY_MEDIUM
    "TVDPI" -> DisplayMetrics.DENSITY_TV
    "HDPI" -> DisplayMetrics.DENSITY_HIGH
    "XHDPI" -> DisplayMetrics.DENSITY_XHIGH
    "XXHDPI" -> DisplayMetrics.DENSITY_XXHIGH
    "XXXHDPI" -> DisplayMetrics.DENSITY_XXXHIGH
    else -> null
}
