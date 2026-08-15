package com.tomasrepcik.shipwing.feature.downloads.data.repository

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import com.android.apksig.ApkVerifier
import com.android.apksig.apk.ApkUtils
import com.android.apksig.internal.apk.AndroidBinXmlParser
import com.android.apksig.util.DataSources
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.appResultOf
import com.tomasrepcik.shipwing.core.security.ArtifactMetadata
import com.tomasrepcik.shipwing.core.security.EncryptedArtifactStore
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.cert.Certificate
import java.util.Locale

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

@Suppress("TooManyFunctions")
class ApkSetVerifier(
    context: Context,
    private val store: EncryptedArtifactStore,
) {
    private val packageManager = context.applicationContext.packageManager

    fun verify(download: DownloadEntity, files: List<String>): AppResult<Unit> = appResultOf(::verificationError) {
        ensure(files.isNotEmpty(), ApkVerificationReason.EMPTY_SET)
        val metadata = ArtifactMetadata(
            download.accountId,
            download.packageName,
            download.versionCode,
            download.expectedDigest.orEmpty(),
        )
        val apks = files.map { fileName -> inspect(fileName, metadata) }
        verifyIdentity(download, apks)
        verifySplitSet(apks)
        verifySigners(download, apks)
    }

    private fun inspect(fileName: String, metadata: ArtifactMetadata): VerifiedApk {
        val source = store.open(fileName, metadata)
        val input = (source as? AppResult.Success)?.value
            ?: throw ApkVerificationException(ApkVerificationReason.ARTIFACT_AUTHENTICATION)
        val bytes = input.use(::readBounded)
        try {
            val dataSource = DataSources.asDataSource(ByteBuffer.wrap(bytes).asReadOnlyBuffer())
            val manifest = ApkUtils.getAndroidManifest(dataSource)
            val verification = ApkVerifier.Builder(dataSource)
                .setMinCheckedPlatformVersion(Build.VERSION.SDK_INT)
                .setMaxCheckedPlatformVersion(Build.VERSION.SDK_INT)
                .build()
                .verify()
            ensure(verification.isVerified, ApkVerificationReason.APK_SIGNATURE)
            val manifestInfo = parseManifest(manifest)
            return VerifiedApk(
                packageName = ApkUtils.getPackageNameFromBinaryAndroidManifest(manifest.duplicate()),
                versionCode = ApkUtils.getLongVersionCodeFromBinaryAndroidManifest(manifest.duplicate()),
                minSdk = ApkUtils.getMinSdkVersionFromBinaryAndroidManifest(manifest.duplicate()),
                splitName = manifestInfo.splitName,
                requiredSplits = manifestInfo.requiredSplits,
                isFeatureSplit = manifestInfo.isFeatureSplit,
                configForSplit = manifestInfo.configForSplit,
                signerDigests = verification.signerCertificates.map { certificate ->
                    certificate.signerDigest()
                }.toSet(),
                lineageDigests = verification.signingCertificateLineage
                    ?.certificatesInLineage
                    .orEmpty()
                    .map { certificate -> certificate.signerDigest() }
                    .toSet(),
            )
        } finally {
            bytes.fill(0)
        }
    }

    private fun verifyIdentity(download: DownloadEntity, apks: List<VerifiedApk>) {
        ensure(
            apks.all { apk -> apk.packageName == download.packageName },
            ApkVerificationReason.PACKAGE_NAME,
        )
        ensure(
            apks.all { apk -> apk.versionCode == download.versionCode },
            ApkVerificationReason.VERSION_CODE,
        )
        ensure(
            apks.all { apk -> apk.minSdk <= Build.VERSION.SDK_INT },
            ApkVerificationReason.ANDROID_VERSION,
        )
    }

    private fun verifySplitSet(apks: List<VerifiedApk>) {
        ensure(apks.count { apk -> apk.splitName == null } == 1, ApkVerificationReason.BASE_APK)
        val splitNames = apks.mapNotNull(VerifiedApk::splitName)
        ensure(splitNames.size == splitNames.distinct().size, ApkVerificationReason.DUPLICATE_SPLIT)
        ensure(
            apks.none { apk -> apk.isFeatureSplit || apk.configForSplit?.let { it != BASE_SPLIT } == true },
            ApkVerificationReason.DYNAMIC_FEATURE,
        )
        val missing = apks.flatMap(VerifiedApk::requiredSplits).toSet() - splitNames.toSet()
        ensure(missing.isEmpty(), ApkVerificationReason.MISSING_SPLIT)
        verifyAbiSplits(splitNames)
    }

    private fun verifyAbiSplits(splitNames: List<String>) {
        val selectedAbis = splitNames.mapNotNull(::abiFromSplitName)
        if (selectedAbis.isEmpty()) return
        val deviceAbis = Build.SUPPORTED_ABIS.map(::normalizeAbi).toSet()
        ensure(selectedAbis.any(deviceAbis::contains), ApkVerificationReason.DEVICE_ABI)
    }

    private fun verifySigners(download: DownloadEntity, apks: List<VerifiedApk>) {
        val signerSets = apks.map(VerifiedApk::signerDigests)
        ensure(
            signerSets.all { signers -> signers.isNotEmpty() && signers == signerSets.first() },
            ApkVerificationReason.SPLIT_SIGNERS,
        )
        val expected = download.expectedDigest?.takeIf(String::isNotBlank)
        if (expected != null) {
            ensure(
                apks.first().signerDigests.any { digest -> digest.matchesExpected(expected) },
                ApkVerificationReason.GOOGLE_CERTIFICATE,
            )
        }
        verifyInstalledSignerCompatibility(download.packageName, apks)
    }

    private fun verifyInstalledSignerCompatibility(packageName: String, apks: List<VerifiedApk>) {
        val installed = try {
            packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } catch (_: PackageManager.NameNotFoundException) {
            return
        }
        val installedDigests = installed.signingInfo?.let { signingInfo ->
            val certificates = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            certificates.map { signature -> signature.toByteArray().signerDigest() }.toSet()
        }.orEmpty()
        val downloadedDigests = apks.flatMap { apk -> apk.signerDigests + apk.lineageDigests }.toSet()
        ensure(
            installedDigests.any(downloadedDigests::contains),
            ApkVerificationReason.INSTALLED_CERTIFICATE,
        )
    }

    private fun parseManifest(manifest: ByteBuffer): ManifestInfo {
        val parser = AndroidBinXmlParser(manifest.duplicate())
        var splitName: String? = null
        var isFeatureSplit = false
        var configForSplit: String? = null
        val requiredSplits = mutableSetOf<String>()
        while (parser.next() != AndroidBinXmlParser.EVENT_END_DOCUMENT) {
            if (parser.eventType != AndroidBinXmlParser.EVENT_START_ELEMENT) continue
            when (parser.name) {
                MANIFEST_ELEMENT -> {
                    splitName = parser.stringAttribute(SPLIT_ATTRIBUTE)
                    isFeatureSplit = parser.booleanAttribute(FEATURE_SPLIT_ATTRIBUTE)
                    configForSplit = parser.stringAttribute(CONFIG_FOR_SPLIT_ATTRIBUTE)
                }
                USES_SPLIT_ELEMENT -> parser.stringAttribute(NAME_ATTRIBUTE)?.let(requiredSplits::add)
            }
        }
        return ManifestInfo(splitName, requiredSplits, isFeatureSplit, configForSplit)
    }

    private fun AndroidBinXmlParser.stringAttribute(name: String): String? {
        repeat(attributeCount) { index ->
            if (
                getAttributeName(index) == name &&
                getAttributeValueType(index) == AndroidBinXmlParser.VALUE_TYPE_STRING
            ) {
                return getAttributeStringValue(index)
            }
        }
        return null
    }

    private fun AndroidBinXmlParser.booleanAttribute(name: String): Boolean {
        repeat(attributeCount) { index ->
            if (
                getAttributeName(index) == name &&
                getAttributeValueType(index) == AndroidBinXmlParser.VALUE_TYPE_BOOLEAN
            ) {
                return getAttributeBooleanValue(index)
            }
        }
        return false
    }

    private fun readBounded(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        var count = input.read(buffer)
        while (count >= 0) {
            if (count > 0) {
                total += count
                ensure(total <= MAX_APK_BYTES, ApkVerificationReason.SIZE_LIMIT)
                output.write(buffer, 0, count)
            }
            count = input.read(buffer)
        }
        buffer.fill(0)
        return output.toByteArray()
    }

    private fun Certificate.signerDigest(): SignerDigest = encoded.signerDigest()

    private fun ByteArray.signerDigest(): SignerDigest {
        val digest = MessageDigest.getInstance(DIGEST_ALGORITHM).digest(this)
        return SignerDigest(
            hex = digest.joinToString("") { byte -> String.format(Locale.ROOT, "%02x", byte) },
            base64 = Base64.encodeToString(digest, Base64.NO_WRAP),
            base64Url = Base64.encodeToString(digest, Base64.NO_WRAP or Base64.URL_SAFE).trimEnd('='),
        )
    }

    private fun SignerDigest.matchesExpected(expected: String): Boolean {
        val normalized = expected.replace(":", "").trim()
        return normalized.equals(hex, ignoreCase = true) || normalized == base64 || normalized.trimEnd('=') == base64Url
    }

    private fun abiFromSplitName(splitName: String): String? {
        val normalized = normalizeAbi(splitName)
        return KNOWN_ABIS.firstOrNull { abi -> normalized.contains(abi) }
    }

    private fun normalizeAbi(value: String): String = value.lowercase(Locale.ROOT).replace('_', '-')

    private fun verificationError(throwable: Throwable): AppError {
        val reason = (throwable as? ApkVerificationException)?.reason
        return AppError(
            code = AppErrorCode.VALIDATION,
            diagnosticMessage = "APK set verification failed: ${reason?.name ?: "UNKNOWN"}",
            cause = throwable,
            context = mapOf("operation" to "apkVerification") +
                reason?.let { value -> mapOf(VERIFICATION_REASON_CONTEXT to value.name) }.orEmpty(),
        )
    }

    private fun ensure(condition: Boolean, reason: ApkVerificationReason) {
        if (!condition) throw ApkVerificationException(reason)
    }

    private data class VerifiedApk(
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

    private data class SignerDigest(
        val hex: String,
        val base64: String,
        val base64Url: String,
    )

    private data class ManifestInfo(
        val splitName: String?,
        val requiredSplits: Set<String>,
        val isFeatureSplit: Boolean,
        val configForSplit: String?,
    )

    private class ApkVerificationException(
        val reason: ApkVerificationReason,
    ) : IllegalArgumentException(reason.name)

    companion object {
        const val VERIFICATION_REASON_CONTEXT = "apkVerificationReason"
        private const val DIGEST_ALGORITHM = "SHA-256"
        private const val BUFFER_SIZE = 64 * 1024
        private const val MAX_APK_BYTES = 512L * 1024 * 1024
        private const val MANIFEST_ELEMENT = "manifest"
        private const val USES_SPLIT_ELEMENT = "uses-split"
        private const val SPLIT_ATTRIBUTE = "split"
        private const val FEATURE_SPLIT_ATTRIBUTE = "isFeatureSplit"
        private const val CONFIG_FOR_SPLIT_ATTRIBUTE = "configForSplit"
        private const val NAME_ATTRIBUTE = "name"
        private const val BASE_SPLIT = "base"
        private val KNOWN_ABIS = setOf("arm64-v8a", "armeabi-v7a", "x86-64", "x86")
    }
}
