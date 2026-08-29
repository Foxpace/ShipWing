package com.tomasrepcik.shipwing.feature.downloads.data.repository

internal data class ApkMetadata(
    val packageName: String,
    val versionCode: Long,
    val minSdk: Int,
    val splitName: String?,
    val requiredSplits: Set<String>,
    val isFeatureSplit: Boolean,
    val configForSplit: String?,
    val signingCertificateDigests: Set<CertificateDigest>,
    val signingLineageDigests: Set<CertificateDigest>,
)

internal data class ApkManifestMetadata(
    val splitName: String?,
    val requiredSplits: Set<String>,
    val isFeatureSplit: Boolean,
    val configForSplit: String?,
)

internal data class CertificateDigest(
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
