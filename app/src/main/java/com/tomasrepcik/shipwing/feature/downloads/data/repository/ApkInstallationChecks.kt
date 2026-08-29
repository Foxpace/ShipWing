package com.tomasrepcik.shipwing.feature.downloads.data.repository

import android.content.pm.PackageManager
import com.tomasrepcik.shipwing.core.common.AppError
import java.util.Locale

/**
 * Establishes that every APK is the exact package and version selected by the user and can run on this
 * Android version. PackageInstaller must never receive an APK merely because its file was downloaded.
 */
internal class PackageIdentityCheck {
    fun findError(input: ApkSetVerificationInput): AppError? = when {
        input.inspectedApks.any { apk -> apk.packageName != input.expectedApkSet.storeAppPackageId.packageName } ->
            createApkVerificationError(APK_REASON_PACKAGE_NAME)
        input.inspectedApks.any { apk -> apk.versionCode != input.expectedApkSet.versionCode } ->
            createApkVerificationError(APK_REASON_VERSION_CODE)
        input.inspectedApks.any { apk -> apk.minSdk > input.deviceSdkVersion } ->
            createApkVerificationError(APK_REASON_ANDROID_VERSION)
        else -> null
    }
}

/**
 * Establishes that the files form one complete base-and-config APK set for this device. ShipWing does not
 * support dynamic-feature or asset-delivery installation, so those sets must fail before Android is invoked.
 */
internal class SplitCompletenessCheck {
    fun findError(input: ApkSetVerificationInput): AppError? {
        val apks = input.inspectedApks
        val splitNames = apks.mapNotNull(ApkMetadata::splitName)
        val missingSplits = apks.flatMap(ApkMetadata::requiredSplits).toSet() - splitNames.toSet()
        val selectedAbis = splitNames.mapNotNull(::parseAbiFromSplitName)

        return when {
            apks.count { apk -> apk.splitName == null } != 1 -> createApkVerificationError(APK_REASON_BASE_APK)
            splitNames.size != splitNames.distinct().size -> createApkVerificationError(APK_REASON_DUPLICATE_SPLIT)
            apks.any { apkMetadata ->
                apkMetadata.isFeatureSplit ||
                    apkMetadata.configForSplit?.let { configuredBaseSplit ->
                        configuredBaseSplit != BASE_SPLIT
                    } == true
            } ->
                createApkVerificationError(APK_REASON_DYNAMIC_FEATURE)
            missingSplits.isNotEmpty() -> createApkVerificationError(APK_REASON_MISSING_SPLIT)
            selectedAbis.isNotEmpty() && selectedAbis.none(input.deviceAbis::contains) ->
                createApkVerificationError(APK_REASON_DEVICE_ABI)
            else -> null
        }
    }

    private fun parseAbiFromSplitName(splitName: String): String? {
        val normalized = splitName.lowercase(Locale.ROOT).replace('_', '-')
        return KNOWN_ABIS.firstOrNull(normalized::contains)
    }

    private companion object {
        private const val BASE_SPLIT = "base"
        private val KNOWN_ABIS = setOf("arm64-v8a", "armeabi-v7a", "x86-64", "x86")
    }
}

/**
 * Establishes that all splits share a signer, match Google Play metadata when available, and can replace the
 * installed package. Android reports these failures late and opaquely, after the user has approved installation.
 */
internal class SigningCompatibilityCheck(
    private val packageManager: PackageManager,
) {
    fun findError(input: ApkSetVerificationInput): AppError? {
        val signerSets = input.inspectedApks.map(ApkMetadata::signingCertificateDigests)
        if (signerSets.any { signers -> signers.isEmpty() || signers != signerSets.first() }) {
            return createApkVerificationError(APK_REASON_SPLIT_SIGNERS)
        }

        val expected = input.expectedApkSet.expectedCertificateSha256?.takeIf(String::isNotBlank)
        val downloadedSigners = input.inspectedApks.first().signingCertificateDigests

        if (expected != null && downloadedSigners.none { digest -> digest.matches(expected) }) {
            return createApkVerificationError(APK_REASON_GOOGLE_CERTIFICATE)
        }

        return findInstalledSignerError(input)
    }

    private fun findInstalledSignerError(input: ApkSetVerificationInput): AppError? {
        val installed = try {
            installedPackage(input.expectedApkSet.storeAppPackageId.packageName)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }

        val installedDigests = installed.signingInfo?.let { signingInfo ->
            val certificates = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            certificates.map { signature -> signature.toByteArray().calculateCertificateDigest() }.toSet()
        }.orEmpty()
        val downloadedDigests = input.inspectedApks.flatMap { apk ->
            apk.signingCertificateDigests + apk.signingLineageDigests
        }.toSet()

        return if (installedDigests.any(downloadedDigests::contains)) null else {
            createApkVerificationError(APK_REASON_INSTALLED_CERTIFICATE)
        }
    }

    private fun installedPackage(packageName: String) =
        packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
}
