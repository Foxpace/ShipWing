package com.tomasrepcik.shipwing.feature.downloads.data.repository

import android.os.Build
import android.util.Base64
import com.android.apksig.ApkVerifier
import com.android.apksig.apk.ApkUtils
import com.android.apksig.internal.apk.AndroidBinXmlParser
import com.android.apksig.util.DataSources
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.appResultOf
import com.tomasrepcik.shipwing.core.security.EncryptedArtifactStore
import com.tomasrepcik.shipwing.core.security.model.ArtifactKey
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Locale

internal class ApkInspector(
    private val store: EncryptedArtifactStore,
) {
    fun inspect(key: ArtifactKey): AppResult<VerifiedApk> {
        val source = store.open(key)
        if (source is AppResult.Failure) return verificationFailure(ApkVerificationReason.ARTIFACT_AUTHENTICATION)
        val bytes = (source as AppResult.Success).value.use(::readBounded)
        if (bytes is AppResult.Failure) return bytes
        val content = (bytes as AppResult.Success).value
        val inspected = appResultOf(
            { throwable -> verificationError(ApkVerificationReason.APK_SIGNATURE, throwable) },
        ) {
            inspectBytes(content)
        }
        content.fill(0)
        return when (inspected) {
            is AppResult.Success -> inspected.value
            is AppResult.Failure -> inspected
        }
    }

    private fun inspectBytes(bytes: ByteArray): AppResult<VerifiedApk> {
        val source = DataSources.asDataSource(ByteBuffer.wrap(bytes).asReadOnlyBuffer())
        val manifest = ApkUtils.getAndroidManifest(source)
        val signature = ApkVerifier.Builder(source)
            .setMinCheckedPlatformVersion(Build.VERSION.SDK_INT)
            .setMaxCheckedPlatformVersion(Build.VERSION.SDK_INT)
            .build()
            .verify()
        if (!signature.isVerified) return verificationFailure(ApkVerificationReason.APK_SIGNATURE)
        val manifestInfo = manifest.parseManifest()
        return AppResult.Success(
            VerifiedApk(
                packageName = ApkUtils.getPackageNameFromBinaryAndroidManifest(manifest.duplicate()),
                versionCode = ApkUtils.getLongVersionCodeFromBinaryAndroidManifest(manifest.duplicate()),
                minSdk = ApkUtils.getMinSdkVersionFromBinaryAndroidManifest(manifest.duplicate()),
                splitName = manifestInfo.splitName,
                requiredSplits = manifestInfo.requiredSplits,
                isFeatureSplit = manifestInfo.isFeatureSplit,
                configForSplit = manifestInfo.configForSplit,
                signerDigests = signature.signerCertificates.map { certificate ->
                    certificate.encoded.signerDigest()
                }.toSet(),
                lineageDigests = signature.signingCertificateLineage
                    ?.certificatesInLineage
                    .orEmpty()
                    .map { certificate -> certificate.encoded.signerDigest() }
                    .toSet(),
            ),
        )
    }

    private fun readBounded(input: InputStream): AppResult<ByteArray> {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        var count = input.read(buffer)
        while (count >= 0) {
            if (count > 0) {
                total += count
                if (total > MAX_APK_BYTES) {
                    buffer.fill(0)
                    return verificationFailure(ApkVerificationReason.SIZE_LIMIT)
                }
                output.write(buffer, 0, count)
            }
            count = input.read(buffer)
        }
        buffer.fill(0)
        return AppResult.Success(output.toByteArray())
    }

    private fun ByteBuffer.parseManifest(): ManifestInfo {
        val parser = AndroidBinXmlParser(duplicate())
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
            val matchesName = getAttributeName(index) == name
            val isString = getAttributeValueType(index) == AndroidBinXmlParser.VALUE_TYPE_STRING
            if (matchesName && isString) return getAttributeStringValue(index)
        }
        return null
    }

    private fun AndroidBinXmlParser.booleanAttribute(name: String): Boolean {
        repeat(attributeCount) { index ->
            val matchesName = getAttributeName(index) == name
            val isBoolean = getAttributeValueType(index) == AndroidBinXmlParser.VALUE_TYPE_BOOLEAN
            if (matchesName && isBoolean) return getAttributeBooleanValue(index)
        }
        return false
    }

    private fun ByteArray.signerDigest(): SignerDigest {
        val digest = MessageDigest.getInstance(DIGEST_ALGORITHM).digest(this)
        return SignerDigest(
            hex = digest.joinToString("") { byte -> String.format(Locale.ROOT, "%02x", byte) },
            base64 = Base64.encodeToString(digest, Base64.NO_WRAP),
            base64Url = Base64.encodeToString(
                digest,
                Base64.NO_WRAP or Base64.URL_SAFE,
            ).trimEnd('='),
        )
    }

    private companion object {
        private const val DIGEST_ALGORITHM = "SHA-256"
        private const val BUFFER_SIZE = 64 * 1024
        private const val MAX_APK_BYTES = 512L * 1024 * 1024
        private const val MANIFEST_ELEMENT = "manifest"
        private const val USES_SPLIT_ELEMENT = "uses-split"
        private const val SPLIT_ATTRIBUTE = "split"
        private const val FEATURE_SPLIT_ATTRIBUTE = "isFeatureSplit"
        private const val CONFIG_FOR_SPLIT_ATTRIBUTE = "configForSplit"
        private const val NAME_ATTRIBUTE = "name"
    }
}
