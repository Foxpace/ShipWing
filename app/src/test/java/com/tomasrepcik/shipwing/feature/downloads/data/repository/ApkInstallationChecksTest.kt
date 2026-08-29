package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.feature.downloads.domain.model.APK_VERIFICATION_REASON_CONTEXT
import com.tomasrepcik.shipwing.test.DataFixtures.apkMetadata
import com.tomasrepcik.shipwing.test.DataFixtures.verificationInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ApkInstallationChecksTest {
    private lateinit var packageIdentity: PackageIdentityCheck
    private lateinit var splitCompleteness: SplitCompletenessCheck

    @Before
    fun setUp() {
        packageIdentity = PackageIdentityCheck()
        splitCompleteness = SplitCompletenessCheck()
    }

    @Test
    fun `Given APK package name matches its download when verified then package-name validation succeeds`() {
        // GIVEN
        val input = verificationInput(listOf(apkMetadata()))

        // WHEN
        val error = packageIdentity.findError(input)

        // THEN
        assertNull(error)
    }

    @Test
    fun `Given an APK package differs from its download when verified then package validation fails`() {
        // GIVEN
        val input = verificationInput(listOf(apkMetadata(packageName = "com.other.app")))

        // WHEN
        val error = packageIdentity.findError(input)

        // THEN
        assertEquals(APK_REASON_PACKAGE_NAME, error.verificationReason())
    }

    @Test
    fun `Given an APK version differs from its download when verified then version validation fails`() {
        // GIVEN
        val input = verificationInput(listOf(apkMetadata(versionCode = 43)))

        // WHEN
        val error = packageIdentity.findError(input)

        // THEN
        assertEquals(APK_REASON_VERSION_CODE, error.verificationReason())
    }

    @Test
    fun `Given an APK requires a newer Android version when verified then SDK validation fails`() {
        // GIVEN
        val input = verificationInput(listOf(apkMetadata(minSdk = 36)))

        // WHEN
        val error = packageIdentity.findError(input)

        // THEN
        assertEquals(APK_REASON_ANDROID_VERSION, error.verificationReason())
    }

    @Test
    fun `Given exactly one base and a supported config split when verified then split validation succeeds`() {
        // GIVEN
        val input = verificationInput(listOf(apkMetadata(), apkMetadata(splitName = "config.arm64_v8a")))

        // WHEN
        val error = splitCompleteness.findError(input)

        // THEN
        assertNull(error)
    }

    @Test
    fun `Given no base APK when splits are verified then base validation fails`() {
        // GIVEN
        val input = verificationInput(listOf(apkMetadata(splitName = "config.arm64_v8a")))

        // WHEN
        val error = splitCompleteness.findError(input)

        // THEN
        assertEquals(APK_REASON_BASE_APK, error.verificationReason())
    }

    @Test
    fun `Given duplicate split names when splits are verified then duplicate validation fails`() {
        // GIVEN
        val input = verificationInput(
            listOf(apkMetadata(), apkMetadata(splitName = "config.en"), apkMetadata(splitName = "config.en")),
        )

        // WHEN
        val error = splitCompleteness.findError(input)

        // THEN
        assertEquals(APK_REASON_DUPLICATE_SPLIT, error.verificationReason())
    }

    @Test
    fun `Given a required split is absent when splits are verified then completeness validation fails`() {
        // GIVEN
        val input = verificationInput(listOf(apkMetadata(requiredSplits = setOf("config.en"))))

        // WHEN
        val error = splitCompleteness.findError(input)

        // THEN
        assertEquals(APK_REASON_MISSING_SPLIT, error.verificationReason())
    }

    @Test
    fun `Given only an unsupported ABI split when splits are verified then device validation fails`() {
        // GIVEN
        val input = verificationInput(listOf(apkMetadata(), apkMetadata(splitName = "config.x86")))

        // WHEN
        val error = splitCompleteness.findError(input)

        // THEN
        assertEquals(APK_REASON_DEVICE_ABI, error.verificationReason())
    }

    @Test
    fun `Given equivalent signer encodings when matched then hexadecimal Base64 and URL forms are accepted`() {
        // GIVEN
        val digest = CertificateDigest(hex = "AABB", base64 = "qrs=", base64Url = "qrs")
        val encoded = listOf("AA:BB", "qrs=", "qrs")

        // WHEN
        val matches = encoded.map(digest::matches)

        // THEN
        assertEquals(listOf(true, true, true), matches)
    }
}

private fun AppError?.verificationReason(): String? = this?.context?.get(APK_VERIFICATION_REASON_CONTEXT)
