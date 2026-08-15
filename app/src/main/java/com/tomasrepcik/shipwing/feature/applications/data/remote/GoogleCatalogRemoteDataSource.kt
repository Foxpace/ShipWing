package com.tomasrepcik.shipwing.feature.applications.data.remote

import android.util.DisplayMetrics
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.network.toNetworkError
import com.tomasrepcik.shipwing.feature.accounts.data.remote.AccessTokenProvider
import java.util.Locale

interface CatalogRemoteDataSource {
    suspend fun catalog(accountId: AccountId): AppResult<RemoteCatalog>
    suspend fun artifacts(accountId: AccountId, packageName: String, versionCode: Long): AppResult<RemoteArtifactSet>
}

data class RemoteCatalog(
    val applications: List<RemoteApplication>,
    val releases: List<RemoteRelease>,
)

data class RemoteApplication(
    val packageName: String,
    val displayName: String,
)

data class RemoteRelease(
    val packageName: String,
    val track: String,
    val trackType: TrackType,
    val releaseName: String,
    val versionCode: Long,
    val lifecycleStatus: String,
    val releaseNotes: String,
)

data class RemoteArtifactSet(
    val urls: List<String>,
    val certificateSha256Hash: String?,
)

enum class ArtifactAvailabilityReason(
    val errorCode: AppErrorCode,
    val explanation: String,
) {
    NO_ARTIFACTS(
        AppErrorCode.NOT_FOUND,
        "Google Play no longer provides an APK for this version.",
    ),
    ASSET_DELIVERY(
        AppErrorCode.VALIDATION,
        "This build requires Play Asset Delivery, which ShipWing does not support.",
    ),
    NO_COMPATIBLE_VARIANT(
        AppErrorCode.VALIDATION,
        "No APK variant matches this device's Android version, ABI, or screen density.",
    ),
    DYNAMIC_FEATURE(
        AppErrorCode.VALIDATION,
        "This build requires dynamic feature delivery, which ShipWing does not support.",
    ),
}

@Suppress("TooManyFunctions")
class GoogleCatalogRemoteDataSource(
    private val tokenProvider: AccessTokenProvider,
    private val reporting: PlayReportingService,
    private val publisher: AndroidPublisherService,
) : CatalogRemoteDataSource {
    override suspend fun catalog(accountId: AccountId): AppResult<RemoteCatalog> {
        val token = when (val result = tokenProvider.token(accountId)) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> return result
        }
        return suspendAppResultOf({ throwable -> throwable.toNetworkError("metadata synchronization") }) {
            val authorization = "Bearer $token"
            val applications = loadApplications(authorization)
            val releases = applications.flatMap { application ->
                loadReleases(application.packageName, authorization)
            }
            RemoteCatalog(applications, releases)
        }
    }

    override suspend fun artifacts(
        accountId: AccountId,
        packageName: String,
        versionCode: Long,
    ): AppResult<RemoteArtifactSet> {
        val token = when (val result = tokenProvider.token(accountId)) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> return result
        }
        return suspendAppResultOf(::artifactLookupError) {
            val response = publisher.generatedApks(packageName, versionCode, "Bearer $token")
            selectArtifacts(response, packageName, versionCode)
        }
    }

    private suspend fun loadApplications(authorization: String): List<RemoteApplication> {
        val applications = mutableListOf<RemoteApplication>()
        var pageToken: String? = null
        do {
            val page = reporting.applications(authorization, pageToken = pageToken)
            applications += page.apps.map { app ->
                RemoteApplication(
                    packageName = app.packageName,
                    displayName = app.displayName?.takeIf(String::isNotBlank) ?: app.packageName,
                )
            }
            pageToken = page.nextPageToken
        } while (!pageToken.isNullOrBlank())
        return applications
    }

    private suspend fun loadReleases(packageName: String, authorization: String): List<RemoteRelease> {
        return reporting.releaseFilterOptions(packageName, authorization).tracks.flatMap { track ->
            track.servingReleases.flatMap { release -> release.toRemote(packageName, track) }
        }
    }

    private fun ReportingReleaseDto.toRemote(
        packageName: String,
        track: ReportingTrackDto,
    ): List<RemoteRelease> = versionCodes.mapNotNull { versionCode ->
        versionCode.toLongOrNull()?.let { parsedVersion ->
            RemoteRelease(
                packageName = packageName,
                track = track.displayName,
                trackType = trackType(track),
                releaseName = displayName?.takeIf(String::isNotBlank) ?: "Version $parsedVersion",
                versionCode = parsedVersion,
                lifecycleStatus = SERVING_STATUS,
                releaseNotes = NO_RELEASE_NOTES,
            )
        }
    }

    private fun trackType(track: ReportingTrackDto): TrackType = when {
        track.type.contains("production", ignoreCase = true) -> TrackType.PRODUCTION
        track.type.contains("open", ignoreCase = true) -> TrackType.OPEN
        track.type.contains("internal", ignoreCase = true) -> TrackType.INTERNAL
        else -> TrackType.CLOSED
    }

    @Suppress("ThrowsCount")
    private fun selectArtifacts(
        response: GeneratedApksResponse,
        packageName: String,
        versionCode: Long,
    ): RemoteArtifactSet {
        val signingKey = response.generatedApksPerSigningKey.firstOrNull()
            ?: throw ArtifactUnavailableException(ArtifactAvailabilityReason.NO_ARTIFACTS)
        if (signingKey.generatedAssetPackSlices.isNotEmpty()) {
            throw ArtifactUnavailableException(ArtifactAvailabilityReason.ASSET_DELIVERY)
        }
        val compatibleVariants = signingKey.targetingInfo?.variant.orEmpty()
            .filter { variant -> variant.targeting.isCompatible() }
            .sortedByDescending { variant -> variant.variantNumber }
            .map { variant -> variant.variantNumber }
        val selected = compatibleSplits(signingKey.generatedSplitApks, compatibleVariants)
            ?: compatibleStandalone(signingKey.generatedStandaloneApks, compatibleVariants)?.let(::listOf)
            ?: signingKey.generatedUniversalApk?.let(::listOf)
        if (selected.isNullOrEmpty()) {
            throw ArtifactUnavailableException(ArtifactAvailabilityReason.NO_COMPATIBLE_VARIANT)
        }
        if (selected.any { apk -> apk.moduleName != null && apk.moduleName != BASE_MODULE }) {
            throw ArtifactUnavailableException(ArtifactAvailabilityReason.DYNAMIC_FEATURE)
        }
        return RemoteArtifactSet(
            urls = selected.map { apk -> downloadUrl(packageName, versionCode, apk.downloadId) },
            certificateSha256Hash = signingKey.certificateSha256Hash,
        )
    }

    private fun compatibleSplits(
        apks: List<GeneratedApkDto>,
        compatibleVariants: List<Int>,
    ): List<GeneratedApkDto>? {
        val byVariant = apks.groupBy(GeneratedApkDto::variantId)
        val preferred = compatibleVariants.firstNotNullOfOrNull { variant -> byVariant[variant] }
        return preferred ?: if (compatibleVariants.isEmpty()) byVariant.values.firstOrNull() else null
    }

    private fun compatibleStandalone(
        apks: List<GeneratedApkDto>,
        compatibleVariants: List<Int>,
    ): GeneratedApkDto? = compatibleVariants.firstNotNullOfOrNull { variant ->
        apks.firstOrNull { apk -> apk.variantId == variant }
    } ?: apks.firstOrNull().takeIf { compatibleVariants.isEmpty() }

    private fun ApkTargetingDto?.isCompatible(): Boolean {
        if (this == null) return true
        val sdk = sdkVersionTargeting?.value?.firstOrNull()?.min
        val abiAliases = abiTargeting?.value.orEmpty().mapNotNull(AbiDto::alias)
        val densities = screenDensityTargeting?.value.orEmpty().mapNotNull { value -> value.targetDensity() }
        val sdkMatches = sdk == null || android.os.Build.VERSION.SDK_INT >= sdk
        val abiMatches = abiAliases.isEmpty() || abiAliases.any(::deviceSupportsAbi)
        val deviceDensity = android.content.res.Resources.getSystem().displayMetrics.densityDpi
        val densityMatches = densities.isEmpty() || densities.contains(deviceDensity)
        return sdkMatches && abiMatches && densityMatches
    }

    private fun deviceSupportsAbi(alias: String): Boolean {
        val normalized = alias.lowercase(Locale.ROOT).replace("_", "-")
        return android.os.Build.SUPPORTED_ABIS.any { abi ->
            normalized.contains(abi.lowercase(Locale.ROOT)) || abi.lowercase(Locale.ROOT).contains(normalized)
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

    private fun downloadUrl(packageName: String, versionCode: Long, downloadId: String): String =
        "$PUBLISHER_BASE/applications/$packageName/generatedApks/$versionCode/downloads/$downloadId:download"

    private fun artifactLookupError(throwable: Throwable): AppError =
        if (throwable is ArtifactUnavailableException) {
            AppError(
                code = throwable.reason.errorCode,
                diagnosticMessage = "Artifact lookup failed: ${throwable.reason.name}",
                cause = throwable,
                context = mapOf(ARTIFACT_REASON_CONTEXT to throwable.reason.name),
            )
        } else {
            throwable.toNetworkError("artifact lookup")
        }

    companion object {
        private const val NO_RELEASE_NOTES = "No release notes provided"
        private const val SERVING_STATUS = "serving"
        private const val BASE_MODULE = "base"
        private const val PUBLISHER_BASE = "https://androidpublisher.googleapis.com/androidpublisher/v3"
        const val ARTIFACT_REASON_CONTEXT = "artifactReason"
    }

    private class ArtifactUnavailableException(
        val reason: ArtifactAvailabilityReason,
    ) : IllegalStateException(reason.name)
}
