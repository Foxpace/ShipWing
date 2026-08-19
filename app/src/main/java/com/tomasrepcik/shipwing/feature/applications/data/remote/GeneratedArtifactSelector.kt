package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppResult

internal class GeneratedArtifactSelector(
    private val device: DeviceProfile,
) {
    fun select(
        response: GeneratedApksResponse,
        packageName: String,
        versionCode: Long,
    ): AppResult<RemoteArtifactSet> {
        val signingKey = response.generatedApksPerSigningKey.firstOrNull()
            ?: return unavailable(ArtifactAvailabilityReason.NO_ARTIFACTS)
        val compatibleVariants = signingKey.targetingInfo?.variant.orEmpty()
            .filter { variant -> variant.targeting.isCompatible(device) }
            .sortedByDescending(SplitApkVariantDto::variantNumber)
            .map(SplitApkVariantDto::variantNumber)
        val selected = compatibleSplits(signingKey.generatedSplitApks, compatibleVariants)
            ?: compatibleStandalone(signingKey.generatedStandaloneApks, compatibleVariants)?.let(::listOf)
            ?: signingKey.generatedUniversalApk?.let(::listOf)
        val unavailableReason = when {
            signingKey.generatedAssetPackSlices.isNotEmpty() -> ArtifactAvailabilityReason.ASSET_DELIVERY
            selected.isNullOrEmpty() -> ArtifactAvailabilityReason.NO_COMPATIBLE_VARIANT
            selected.any { apk -> apk.moduleName != null && apk.moduleName != BASE_MODULE } ->
                ArtifactAvailabilityReason.DYNAMIC_FEATURE
            else -> null
        }
        return if (unavailableReason != null) {
            unavailable(unavailableReason)
        } else {
            AppResult.Success(
                RemoteArtifactSet(
                    urls = selected.orEmpty().map { apk -> downloadUrl(packageName, versionCode, apk.downloadId) },
                    certificateSha256Hash = signingKey.certificateSha256Hash,
                ),
            )
        }
    }

    private fun compatibleSplits(
        apks: List<GeneratedApkDto>,
        compatibleVariants: List<Int>,
    ): List<GeneratedApkDto>? {
        val byVariant = apks.groupBy(GeneratedApkDto::variantId)
        val preferred = compatibleVariants.firstNotNullOfOrNull(byVariant::get)
        return preferred ?: if (compatibleVariants.isEmpty()) byVariant.values.firstOrNull() else null
    }

    private fun compatibleStandalone(
        apks: List<GeneratedApkDto>,
        compatibleVariants: List<Int>,
    ): GeneratedApkDto? = compatibleVariants.firstNotNullOfOrNull { variant ->
        apks.firstOrNull { apk -> apk.variantId == variant }
    } ?: apks.firstOrNull().takeIf { compatibleVariants.isEmpty() }

    private fun downloadUrl(packageName: String, versionCode: Long, downloadId: String): String =
        "$PUBLISHER_BASE/applications/$packageName/generatedApks/$versionCode/downloads/$downloadId:download"

    private fun <T> unavailable(reason: ArtifactAvailabilityReason): AppResult<T> = AppResult.Failure(
        AppError(
            code = reason.errorCode,
            diagnosticMessage = "Artifact lookup failed: ${reason.name}",
            context = mapOf(ARTIFACT_REASON_CONTEXT to reason.name),
        ),
    )

    companion object {
        const val ARTIFACT_REASON_CONTEXT = "artifactReason"
        private const val BASE_MODULE = "base"
        private const val PUBLISHER_BASE = "https://androidpublisher.googleapis.com/androidpublisher/v3"
    }
}
