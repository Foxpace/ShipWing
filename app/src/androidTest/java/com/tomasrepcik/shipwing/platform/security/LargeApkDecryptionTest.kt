package com.tomasrepcik.shipwing.platform.security

import com.tomasrepcik.shipwing.platform.AppResult
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LargeApkDecryptionTest {
    @Test
    fun givenALargeApkWhenDecryptedWithAndroidKeystoreThenAllBytesAndAuthenticationSurvive() {
        // GIVEN
        val encryption = DataEncryption(AndroidEncryptionKeyProvider())
        assertTrue(encryption.createKeyIfMissing(EncryptionKey.APK_FILE) is AppResult.Success)
        val plaintext = ByteArray(4 * 1024 * 1024) { it.toByte() }
        val associatedData = "large-apk-test".encodeToByteArray()
        val encrypted = encryption.encrypt(EncryptionKey.APK_FILE, plaintext, associatedData) as AppResult.Success
        // WHEN
        val result = encryption.decrypt(EncryptionKey.APK_FILE, encrypted.value, associatedData)
        // THEN
        assertArrayEquals(plaintext, (result as AppResult.Success).value)
        // WHEN
        val wrongContext = encryption.decrypt(EncryptionKey.APK_FILE, encrypted.value, byteArrayOf())
        // THEN
        assertTrue(wrongContext is AppResult.Failure)
    }
}
