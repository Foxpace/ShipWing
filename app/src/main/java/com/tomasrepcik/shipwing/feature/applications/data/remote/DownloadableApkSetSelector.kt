package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppResult

internal class DownloadableApkSetSelector(
    private val currentDevice: DeviceProfile,
) {
    fun selectForDevice(
        googlePlayApks: GooglePlayApksResponse,
        packageName: String,
        versionCode: Long,
    ): AppResult<DownloadableApkSet> {
        val googlePlayApkSet = googlePlayApks.apkSetsBySigningKey.firstOrNull()
            ?: return createUnavailableResult(DownloadableApkSetUnavailableReason.NO_APKS)
        val compatibleVariantNumbers = googlePlayApkSet.targetingInfo?.variant.orEmpty()
            .filter { googlePlayVariant -> googlePlayVariant.targeting.isCompatible(currentDevice) }
            .sortedByDescending(SplitApkVariantDto::variantNumber)
            .map(SplitApkVariantDto::variantNumber)
        val selectedApks = findCompatibleSplits(
            googlePlayApkSet.splitApks,
            compatibleVariantNumbers,
        ) ?: findCompatibleStandalone(
            googlePlayApkSet.standaloneApks,
            compatibleVariantNumbers,
        )?.let(::listOf) ?: googlePlayApkSet.universalApk?.let(::listOf)
        val unavailableReason = when {
            googlePlayApkSet.assetPackSlices.isNotEmpty() -> DownloadableApkSetUnavailableReason.ASSET_DELIVERY
            selectedApks.isNullOrEmpty() -> DownloadableApkSetUnavailableReason.NO_COMPATIBLE_VARIANT
            selectedApks.any { googlePlayApk ->
                googlePlayApk.moduleName != null && googlePlayApk.moduleName != BASE_MODULE
            } ->
                DownloadableApkSetUnavailableReason.DYNAMIC_FEATURE
            else -> null
        }
        return if (unavailableReason != null) {
            createUnavailableResult(unavailableReason)
        } else {
            AppResult.Success(
                DownloadableApkSet(
                    downloadUrls = selectedApks.orEmpty().map { googlePlayApk ->
                        buildApkDownloadUrl(packageName, versionCode, googlePlayApk.downloadId)
                    },
                    certificateSha256Hash = googlePlayApkSet.certificateSha256Hash,
                ),
            )
        }
    }

    private fun findCompatibleSplits(
        googlePlayApks: List<GooglePlayApkDto>,
        compatibleVariantNumbers: List<Int>,
    ): List<GooglePlayApkDto>? {
        val googlePlayApksByVariantNumber = googlePlayApks.groupBy(GooglePlayApkDto::variantId)
        val preferredApks = compatibleVariantNumbers.firstNotNullOfOrNull(googlePlayApksByVariantNumber::get)
        return preferredApks ?: if (compatibleVariantNumbers.isEmpty()) {
            googlePlayApksByVariantNumber.values.firstOrNull()
        } else {
            null
        }
    }

    private fun findCompatibleStandalone(
        googlePlayApks: List<GooglePlayApkDto>,
        compatibleVariantNumbers: List<Int>,
    ): GooglePlayApkDto? = compatibleVariantNumbers.firstNotNullOfOrNull { compatibleVariantNumber ->
        googlePlayApks.firstOrNull { googlePlayApk -> googlePlayApk.variantId == compatibleVariantNumber }
    } ?: googlePlayApks.firstOrNull().takeIf { compatibleVariantNumbers.isEmpty() }

    private fun buildApkDownloadUrl(
        packageName: String,
        versionCode: Long,
        downloadId: String,
    ): String =
        "$PUBLISHER_BASE/applications/$packageName/generatedApks/$versionCode/downloads/$downloadId:download"

    private fun <T> createUnavailableResult(
        reason: DownloadableApkSetUnavailableReason,
    ): AppResult<T> = AppResult.Failure(
        AppError(
            code = reason.errorCode,
            diagnosticMessage = "Downloadable APK set lookup failed: ${reason.name}",
            context = mapOf(APK_SET_UNAVAILABLE_REASON_CONTEXT to reason.name),
        ),
    )

    companion object {
        const val APK_SET_UNAVAILABLE_REASON_CONTEXT = "downloadableApkSetUnavailableReason"
        private const val BASE_MODULE = "base"
        private const val PUBLISHER_BASE = "https://androidpublisher.googleapis.com/androidpublisher/v3"
    }
}
