package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity

enum class ApkVerificationReason(val explanation: String) {
    EMPTY_SET("The downloaded APK set is empty."),
    ARTIFACT_AUTHENTICATION("The encrypted APK could not be authenticated."),
    APK_SIGNATURE("An APK has an invalid Android signature."),
    PACKAGE_NAME("The downloaded APK package name does not match the selected application."),
    VERSION_CODE("The downloaded APK version does not match the selected build."),
    ANDROID_VERSION("This build requires a newer Android version."),
    BASE_APK("The APK set does not contain exactly one base APK."),
    DUPLICATE_SPLIT("The APK set contains duplicate splits."),
    DYNAMIC_FEATURE("This build requires unsupported dynamic feature delivery."),
    MISSING_SPLIT("The APK set is missing a required split."),
    DEVICE_ABI("The APK set does not support this device's ABI."),
    SPLIT_SIGNERS("The APK splits are not signed consistently."),
    GOOGLE_CERTIFICATE("The APK signing certificate does not match Google Play metadata."),
    INSTALLED_CERTIFICATE("The APK signing certificate is incompatible with the installed application."),
    SIZE_LIMIT("The APK exceeds ShipWing's secure verification size limit."),
}

internal data class ApkVerificationContext(
    val download: DownloadEntity,
    val apks: List<VerifiedApk>,
    val sdkVersion: Int,
    val deviceAbis: Set<String>,
)

internal data class VerifiedApk(
    val packageName: String,
    val versionCode: Long,
    val minSdk: Int,
    val splitName: String?,
    val requiredSplits: Set<String>,
    val isFeatureSplit: Boolean,
    val configForSplit: String?,
    val signerDigests: Set<SignerDigest>,
    val lineageDigests: Set<SignerDigest>,
)

internal data class SignerDigest(
    val hex: String,
    val base64: String,
    val base64Url: String,
) {
    fun matches(expected: String): Boolean {
        val normalized = expected.replace(":", "").trim()
        return normalized.equals(hex, ignoreCase = true) ||
            normalized == base64 ||
            normalized.trimEnd('=') == base64Url
    }
}

internal data class ManifestInfo(
    val splitName: String?,
    val requiredSplits: Set<String>,
    val isFeatureSplit: Boolean,
    val configForSplit: String?,
)
