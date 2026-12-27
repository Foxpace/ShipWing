package com.tomasrepcik.shipwing.storeapps.googleplay

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.TrackType

internal class DownloadableApkSetSelector(
    private val currentDevice: DeviceProfile,
) {
    fun selectForDevice(
        googlePlayApks: GooglePlayApksResponse,
        packageName: String,
        versionCode: Long,
        trackType: TrackType,
    ): AppResult<DownloadableApkSet> {
        var firstFailure: AppResult.Failure? = null
        for (apkSet in googlePlayApks.apkSetsBySigningKey.orEmpty()) {
            when (val selection = selectSignedApks(apkSet, packageName, versionCode, trackType)) {
                is AppResult.Success -> return selection
                is AppResult.Failure -> firstFailure = firstFailure ?: selection
            }
        }
        return firstFailure ?: createUnavailableResult(DownloadableApkSetUnavailableReason.NO_APKS)
    }

    private fun selectSignedApks(
        googlePlayApkSet: GooglePlayApkSetDto,
        packageName: String,
        versionCode: Long,
        trackType: TrackType,
    ): AppResult<DownloadableApkSet> {
        val variants = googlePlayApkSet.targetingInfo?.variant.orEmpty()
        val compatibleVariantNumbers = variants
            .filter { googlePlayVariant -> googlePlayVariant.targeting.isCompatible(currentDevice) }
            .sortedByDescending(SplitApkVariantDto::variantNumber)
            .map(SplitApkVariantDto::variantNumber)
        if (variants.isNotEmpty() && compatibleVariantNumbers.isEmpty()) {
            return createUnavailableResult(DownloadableApkSetUnavailableReason.NO_COMPATIBLE_VARIANT)
        }
        val selectedApks = findCompatibleApks(googlePlayApkSet, compatibleVariantNumbers, trackType)
        val unavailableReason = findUnavailableReason(googlePlayApkSet, selectedApks)
        return if (unavailableReason == null) {
            AppResult.Success(
                DownloadableApkSet(
                    downloadUrls = selectedApks.orEmpty().map { apk ->
                        buildApkDownloadUrl(packageName, versionCode, apk.downloadId)
                    },
                    certificateSha256Hash = googlePlayApkSet.certificateSha256Hash,
                ),
            )
        } else {
            createUnavailableResult(unavailableReason)
        }
    }

    private fun findCompatibleApks(
        apkSet: GooglePlayApkSetDto,
        compatibleVariantNumbers: List<Int>,
        trackType: TrackType,
    ): List<GooglePlayApkDto>? {
        if (trackType == TrackType.INTERNAL) {
            val testingApks = findCompatibleVariant(
                apkSet.unprotectedSplitApks,
                apkSet.unprotectedStandaloneApks,
                compatibleVariantNumbers,
            )
            if (testingApks != null && testingApks.none(::requiresDynamicFeature)) return testingApks
        }
        return findCompatibleVariant(apkSet.splitApks, apkSet.standaloneApks, compatibleVariantNumbers)
            ?: apkSet.universalApk?.let(::listOf)
    }

    private fun findCompatibleVariant(
        splits: List<GooglePlayApkDto>?,
        standalone: List<GooglePlayApkDto>?,
        compatibleVariantNumbers: List<Int>,
    ): List<GooglePlayApkDto>? =
        findCompatibleSplits(splits.orEmpty(), compatibleVariantNumbers)
            ?: findCompatibleStandalone(standalone.orEmpty(), compatibleVariantNumbers)?.let(::listOf)

    private fun findUnavailableReason(
        apkSet: GooglePlayApkSetDto,
        selectedApks: List<GooglePlayApkDto>?,
    ): DownloadableApkSetUnavailableReason? = when {
        !apkSet.assetPackSlices.isNullOrEmpty() -> DownloadableApkSetUnavailableReason.ASSET_DELIVERY
        selectedApks.isNullOrEmpty() -> DownloadableApkSetUnavailableReason.NO_COMPATIBLE_VARIANT
        selectedApks.any(::requiresDynamicFeature) -> DownloadableApkSetUnavailableReason.DYNAMIC_FEATURE
        else -> null
    }

    private fun requiresDynamicFeature(apk: GooglePlayApkDto): Boolean =
        apk.moduleName != null && apk.moduleName != BASE_MODULE

    private fun findCompatibleSplits(
        googlePlayApks: List<GooglePlayApkDto>,
        compatibleVariantNumbers: List<Int>,
    ): List<GooglePlayApkDto>? {
        val googlePlayApksByVariantNumber = googlePlayApks.groupBy(GooglePlayApkDto::variantId)
        if (compatibleVariantNumbers.isEmpty()) {
            return googlePlayApksByVariantNumber.values.firstOrNull()
        }
        return compatibleVariantNumbers.firstNotNullOfOrNull(googlePlayApksByVariantNumber::get)
    }

    private fun findCompatibleStandalone(
        googlePlayApks: List<GooglePlayApkDto>,
        compatibleVariantNumbers: List<Int>,
    ): GooglePlayApkDto? {
        if (compatibleVariantNumbers.isEmpty()) return googlePlayApks.firstOrNull()

        return compatibleVariantNumbers.firstNotNullOfOrNull { variantNumber ->
            googlePlayApks.firstOrNull { apk -> apk.variantId == variantNumber }
        }
    }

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
