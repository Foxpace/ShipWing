package com.tomasrepcik.shipwing.feature.downloads.data.repository

import android.content.pm.PackageManager
import java.util.Locale

internal fun interface ApkVerificationStrategy {
    fun verify(context: ApkVerificationContext): ApkVerificationReason?
}

internal class ApkIdentityVerificationStrategy : ApkVerificationStrategy {
    override fun verify(context: ApkVerificationContext): ApkVerificationReason? = when {
        context.apks.any { apk -> apk.packageName != context.download.packageName } ->
            ApkVerificationReason.PACKAGE_NAME
        context.apks.any { apk -> apk.versionCode != context.download.versionCode } ->
            ApkVerificationReason.VERSION_CODE
        context.apks.any { apk -> apk.minSdk > context.sdkVersion } ->
            ApkVerificationReason.ANDROID_VERSION
        else -> null
    }
}

internal class ApkSplitVerificationStrategy : ApkVerificationStrategy {
    override fun verify(context: ApkVerificationContext): ApkVerificationReason? {
        val apks = context.apks
        val splitNames = apks.mapNotNull(VerifiedApk::splitName)
        val missing = apks.flatMap(VerifiedApk::requiredSplits).toSet() - splitNames.toSet()
        val selectedAbis = splitNames.mapNotNull(::abiFromSplitName)
        return when {
            apks.count { apk -> apk.splitName == null } != 1 -> ApkVerificationReason.BASE_APK
            splitNames.size != splitNames.distinct().size -> ApkVerificationReason.DUPLICATE_SPLIT
            apks.any { apk -> apk.isFeatureSplit || apk.configForSplit?.let { it != BASE_SPLIT } == true } ->
                ApkVerificationReason.DYNAMIC_FEATURE
            missing.isNotEmpty() -> ApkVerificationReason.MISSING_SPLIT
            selectedAbis.isNotEmpty() && selectedAbis.none(context.deviceAbis::contains) ->
                ApkVerificationReason.DEVICE_ABI
            else -> null
        }
    }

    private fun abiFromSplitName(splitName: String): String? {
        val normalized = normalizeAbi(splitName)
        return KNOWN_ABIS.firstOrNull(normalized::contains)
    }

    private fun normalizeAbi(value: String): String = value.lowercase(Locale.ROOT).replace('_', '-')

    private companion object {
        private const val BASE_SPLIT = "base"
        private val KNOWN_ABIS = setOf("arm64-v8a", "armeabi-v7a", "x86-64", "x86")
    }
}

internal class ApkSignerVerificationStrategy(
    private val packageManager: PackageManager,
) : ApkVerificationStrategy {
    override fun verify(context: ApkVerificationContext): ApkVerificationReason? {
        val signerSets = context.apks.map(VerifiedApk::signerDigests)
        if (signerSets.any { signers -> signers.isEmpty() || signers != signerSets.first() }) {
            return ApkVerificationReason.SPLIT_SIGNERS
        }
        val expected = context.download.expectedDigest?.takeIf(String::isNotBlank)
        val downloadedSigners = context.apks.first().signerDigests
        if (expected != null && downloadedSigners.none { digest -> digest.matches(expected) }) {
            return ApkVerificationReason.GOOGLE_CERTIFICATE
        }
        return verifyInstalledSigner(context)
    }

    private fun verifyInstalledSigner(context: ApkVerificationContext): ApkVerificationReason? {
        val installed = try {
            packageManager.getPackageInfo(context.download.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }
        val installedDigests = installed.signingInfo?.let { signingInfo ->
            val certificates = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            certificates.map { signature -> signature.toByteArray().signerDigest() }.toSet()
        }.orEmpty()
        val downloadedDigests = context.apks.flatMap { apk -> apk.signerDigests + apk.lineageDigests }.toSet()
        return if (installedDigests.any(downloadedDigests::contains)) null else {
            ApkVerificationReason.INSTALLED_CERTIFICATE
        }
    }
}
