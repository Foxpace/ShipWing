package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.test.DataFixtures.verificationContext
import com.tomasrepcik.shipwing.test.DataFixtures.verifiedApk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ApkVerificationStrategiesTest {
    private lateinit var identity: ApkIdentityVerificationStrategy
    private lateinit var splits: ApkSplitVerificationStrategy

    @Before
    fun setUp() {
        identity = ApkIdentityVerificationStrategy()
        splits = ApkSplitVerificationStrategy()
    }

    @Test
    fun `Given APK identity matches its download when verified then identity validation succeeds`() {
        // GIVEN
        val context = verificationContext(listOf(verifiedApk()))

        // WHEN
        val reason = identity.verify(context)

        // THEN
        assertNull(reason)
    }

    @Test
    fun `Given an APK package differs from its download when verified then package validation fails`() {
        // GIVEN
        val context = verificationContext(listOf(verifiedApk(packageName = "com.other.app")))

        // WHEN
        val reason = identity.verify(context)

        // THEN
        assertEquals(ApkVerificationReason.PACKAGE_NAME, reason)
    }

    @Test
    fun `Given an APK version differs from its download when verified then version validation fails`() {
        // GIVEN
        val context = verificationContext(listOf(verifiedApk(versionCode = 43)))

        // WHEN
        val reason = identity.verify(context)

        // THEN
        assertEquals(ApkVerificationReason.VERSION_CODE, reason)
    }

    @Test
    fun `Given an APK requires a newer Android version when verified then SDK validation fails`() {
        // GIVEN
        val context = verificationContext(listOf(verifiedApk(minSdk = 36)))

        // WHEN
        val reason = identity.verify(context)

        // THEN
        assertEquals(ApkVerificationReason.ANDROID_VERSION, reason)
    }

    @Test
    fun `Given exactly one base and a supported config split when verified then split validation succeeds`() {
        // GIVEN
        val context = verificationContext(listOf(verifiedApk(), verifiedApk(splitName = "config.arm64_v8a")))

        // WHEN
        val reason = splits.verify(context)

        // THEN
        assertNull(reason)
    }

    @Test
    fun `Given no base APK when splits are verified then base validation fails`() {
        // GIVEN
        val context = verificationContext(listOf(verifiedApk(splitName = "config.arm64_v8a")))

        // WHEN
        val reason = splits.verify(context)

        // THEN
        assertEquals(ApkVerificationReason.BASE_APK, reason)
    }

    @Test
    fun `Given duplicate split names when splits are verified then duplicate validation fails`() {
        // GIVEN
        val context = verificationContext(
            listOf(verifiedApk(), verifiedApk(splitName = "config.en"), verifiedApk(splitName = "config.en")),
        )

        // WHEN
        val reason = splits.verify(context)

        // THEN
        assertEquals(ApkVerificationReason.DUPLICATE_SPLIT, reason)
    }

    @Test
    fun `Given a required split is absent when splits are verified then completeness validation fails`() {
        // GIVEN
        val context = verificationContext(listOf(verifiedApk(requiredSplits = setOf("config.en"))))

        // WHEN
        val reason = splits.verify(context)

        // THEN
        assertEquals(ApkVerificationReason.MISSING_SPLIT, reason)
    }

    @Test
    fun `Given only an unsupported ABI split when splits are verified then device validation fails`() {
        // GIVEN
        val context = verificationContext(listOf(verifiedApk(), verifiedApk(splitName = "config.x86")))

        // WHEN
        val reason = splits.verify(context)

        // THEN
        assertEquals(ApkVerificationReason.DEVICE_ABI, reason)
    }

    @Test
    fun `Given equivalent signer encodings when matched then hexadecimal Base64 and URL forms are accepted`() {
        // GIVEN
        val digest = SignerDigest(hex = "AABB", base64 = "qrs=", base64Url = "qrs")
        val encoded = listOf("AA:BB", "qrs=", "qrs")

        // WHEN
        val matches = encoded.map(digest::matches)

        // THEN
        assertEquals(listOf(true, true, true), matches)
    }

}
