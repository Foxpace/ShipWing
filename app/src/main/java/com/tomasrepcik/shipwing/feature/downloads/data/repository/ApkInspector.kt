package com.tomasrepcik.shipwing.feature.downloads.data.repository

import android.os.Build
import com.android.apksig.ApkVerifier
import com.android.apksig.apk.ApkUtils
import com.android.apksig.internal.apk.AndroidBinXmlParser
import com.android.apksig.util.DataSources
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runAsAppResult
import com.tomasrepcik.shipwing.core.security.StoredApkFileStore
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileKey
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer

internal class ApkInspector(
    private val localApkFiles: StoredApkFileStore,
) {
    fun inspect(localApkFileKey: StoredApkFileKey): AppResult<ApkMetadata> {
        val localApkFileBytesResult = localApkFiles.read(localApkFileKey, ::readBounded)
        if (localApkFileBytesResult is AppResult.Failure) {
            return if (localApkFileBytesResult.error.code == AppErrorCode.STORAGE) {
                createApkVerificationFailure(
                    APK_REASON_FILE_AUTHENTICATION,
                    localApkFileBytesResult.error.cause,
                )
            } else {
                localApkFileBytesResult
            }
        }

        val localApkFileBytes = (localApkFileBytesResult as AppResult.Success).value
        val inspectionResult = runAsAppResult(
            { throwable -> createApkVerificationError(APK_REASON_SIGNATURE, throwable) },
        ) {
            inspectBytes(localApkFileBytes)
        }

        localApkFileBytes.fill(0)

        return when (inspectionResult) {
            is AppResult.Success -> inspectionResult.value
            is AppResult.Failure -> inspectionResult
        }
    }

    private fun inspectBytes(bytes: ByteArray): AppResult<ApkMetadata> {
        val source = DataSources.asDataSource(ByteBuffer.wrap(bytes).asReadOnlyBuffer())
        val manifest = ApkUtils.getAndroidManifest(source)
        val signature = ApkVerifier.Builder(source)
            .setMinCheckedPlatformVersion(Build.VERSION.SDK_INT)
            .setMaxCheckedPlatformVersion(Build.VERSION.SDK_INT)
            .build()
            .verify()
        if (!signature.isVerified) return createApkVerificationFailure(APK_REASON_SIGNATURE)

        val manifestMetadata = manifest.parseManifest()

        return AppResult.Success(
            ApkMetadata(
                packageName = ApkUtils.getPackageNameFromBinaryAndroidManifest(manifest.duplicate()),
                versionCode = ApkUtils.getLongVersionCodeFromBinaryAndroidManifest(manifest.duplicate()),
                minSdk = ApkUtils.getMinSdkVersionFromBinaryAndroidManifest(manifest.duplicate()),
                splitName = manifestMetadata.splitName,
                requiredSplits = manifestMetadata.requiredSplits,
                isFeatureSplit = manifestMetadata.isFeatureSplit,
                configForSplit = manifestMetadata.configForSplit,
                signingCertificateDigests = signature.signerCertificates.map { certificate ->
                    certificate.encoded.calculateCertificateDigest()
                }.toSet(),
                signingLineageDigests = signature.signingCertificateLineage
                    ?.certificatesInLineage
                    .orEmpty()
                    .map { certificate -> certificate.encoded.calculateCertificateDigest() }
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
                    return createApkVerificationFailure(APK_REASON_SIZE_LIMIT)
                }
                output.write(buffer, 0, count)
            }
            count = input.read(buffer)
        }

        buffer.fill(0)

        return AppResult.Success(output.toByteArray())
    }

    private fun ByteBuffer.parseManifest(): ApkManifestMetadata {
        val parser = AndroidBinXmlParser(duplicate())
        var splitName: String? = null
        var isFeatureSplit = false
        var configForSplit: String? = null
        val requiredSplits = mutableSetOf<String>()

        while (parser.next() != AndroidBinXmlParser.EVENT_END_DOCUMENT) {
            if (parser.eventType != AndroidBinXmlParser.EVENT_START_ELEMENT) continue
            when (parser.name) {
                MANIFEST_ELEMENT -> {
                    splitName = parser.readStringAttribute(SPLIT_ATTRIBUTE)
                    isFeatureSplit = parser.readBooleanAttribute(FEATURE_SPLIT_ATTRIBUTE)
                    configForSplit = parser.readStringAttribute(CONFIG_FOR_SPLIT_ATTRIBUTE)
                }
                USES_SPLIT_ELEMENT -> parser.readStringAttribute(NAME_ATTRIBUTE)?.let(requiredSplits::add)
            }
        }

        return ApkManifestMetadata(splitName, requiredSplits, isFeatureSplit, configForSplit)
    }

    private fun AndroidBinXmlParser.readStringAttribute(name: String): String? {
        repeat(attributeCount) { index ->
            val matchesName = getAttributeName(index) == name
            val isString = getAttributeValueType(index) == AndroidBinXmlParser.VALUE_TYPE_STRING
            if (matchesName && isString) return getAttributeStringValue(index)
        }

        return null
    }

    private fun AndroidBinXmlParser.readBooleanAttribute(name: String): Boolean {
        repeat(attributeCount) { index ->
            val matchesName = getAttributeName(index) == name
            val isBoolean = getAttributeValueType(index) == AndroidBinXmlParser.VALUE_TYPE_BOOLEAN
            if (matchesName && isBoolean) return getAttributeBooleanValue(index)
        }

        return false
    }

    private companion object {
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
