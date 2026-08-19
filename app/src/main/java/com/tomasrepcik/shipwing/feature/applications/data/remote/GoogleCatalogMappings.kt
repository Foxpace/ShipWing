package com.tomasrepcik.shipwing.feature.applications.data.remote

import android.util.DisplayMetrics
import com.tomasrepcik.shipwing.core.model.TrackType
import java.util.Locale

internal fun ReportingApp.toRemote(): RemoteApplication = RemoteApplication(
    packageName = packageName,
    displayName = displayName?.takeIf(String::isNotBlank) ?: packageName,
)

internal fun ReportingReleaseDto.toRemote(packageName: String, track: ReportingTrackDto): List<RemoteRelease> =
    versionCodes.mapNotNull { versionCode ->
        versionCode.toLongOrNull()?.let { parsedVersion ->
            RemoteRelease(
                packageName = packageName,
                track = track.displayName,
                trackType = track.trackType(),
                releaseName = displayName?.takeIf(String::isNotBlank) ?: "Version $parsedVersion",
                versionCode = parsedVersion,
                lifecycleStatus = "serving",
                releaseNotes = "No release notes provided",
            )
        }
    }

internal fun ReportingTrackDto.trackType(): TrackType = when {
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
