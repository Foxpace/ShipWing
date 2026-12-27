package com.tomasrepcik.shipwing.platform.security

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.testing.InMemoryEncryptionKeyProvider
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.Base64
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DataEncryptionTest {
    private lateinit var keys: InMemoryEncryptionKeyProvider
    private lateinit var sut: DataEncryption

    @Before
    fun setUp() {
        keys = InMemoryEncryptionKeyProvider()
        sut = DataEncryption(keys)
    }

    @Test
    fun `Given a large encrypted APK when read then decryption consumes large blocks`() {
        // GIVEN
        sut.createKeyIfMissing(EncryptionKey.APK_FILE)
        val plaintext = ByteArray(256 * 1024) { it.toByte() }
        val encoded = sut.encrypt(EncryptionKey.APK_FILE, plaintext) as AppResult.Success
        var blockReads = 0
        val input = object : java.io.ByteArrayInputStream(Base64.getDecoder().decode(encoded.value)) {
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                blockReads++
                return super.read(buffer, offset, length)
            }
        }
        // WHEN
        val stream = sut.createDecryptingStream(input, EncryptionKey.APK_FILE) as AppResult.Success
        val decrypted = stream.value.use { it.readBytes() }
        // THEN
        assertArrayEquals(plaintext, decrypted)
        assertTrue("Large APKs must not trigger hundreds of tiny cipher updates", blockReads < 10)
    }

    @Test
    fun `Given a truncated large encrypted APK when read then authentication fails`() {
        // GIVEN
        sut.createKeyIfMissing(EncryptionKey.APK_FILE)
        val plaintext = ByteArray(256 * 1024) { it.toByte() }
        val encoded = sut.encrypt(EncryptionKey.APK_FILE, plaintext) as AppResult.Success
        val ciphertext = Base64.getDecoder().decode(encoded.value).dropLast(1).toByteArray()
        // WHEN
        val result = sut.decrypt(EncryptionKey.APK_FILE, Base64.getEncoder().encodeToString(ciphertext))
        // THEN
        assertTrue(result is AppResult.Failure)
    }

    @Test
    fun `Given plaintext and associated data when encrypted and decrypted then the plaintext round trips`() {
        // GIVEN
        val plaintext = "secret".encodeToByteArray()
        val associatedData = DataEncryption.encodeAssociatedData("account")
        sut.createKeyIfMissing(EncryptionKey.ACCOUNT_CREDENTIAL)

        // WHEN
        val encrypted = sut.encrypt(EncryptionKey.ACCOUNT_CREDENTIAL, plaintext, associatedData)
        val decrypted = sut.decrypt(
            EncryptionKey.ACCOUNT_CREDENTIAL,
            (encrypted as AppResult.Success).value,
            associatedData,
        )

        // THEN
        assertArrayEquals(plaintext, (decrypted as AppResult.Success).value)
    }

    @Test
    fun `Given a streamed payload when decrypted through the value API then the shared format is readable`() {
        // GIVEN
        val plaintext = ByteArray(128) { index -> index.toByte() }
        val output = ByteArrayOutputStream()
        sut.createKeyIfMissing(EncryptionKey.APK_FILE)
        val streamResult = sut.createEncryptingStream(output, EncryptionKey.APK_FILE)
        (streamResult as AppResult.Success).value.use { encryptingStream -> encryptingStream.write(plaintext) }

        // WHEN
        val decrypted = sut.decrypt(
            EncryptionKey.APK_FILE,
            Base64.getEncoder().encodeToString(output.toByteArray()),
        )

        // THEN
        assertArrayEquals(plaintext, (decrypted as AppResult.Success).value)
    }

    @Test
    fun `Given different associated data when a payload is decrypted then authentication fails closed`() {
        // GIVEN
        sut.createKeyIfMissing(EncryptionKey.DATABASE_PASSPHRASE)
        val encrypted = sut.encrypt(
            EncryptionKey.DATABASE_PASSPHRASE,
            "passphrase".encodeToByteArray(),
            DataEncryption.encodeAssociatedData("shipwing.db"),
        ) as AppResult.Success

        // WHEN
        val decryptionResult = sut.decrypt(
            EncryptionKey.DATABASE_PASSPHRASE,
            encrypted.value,
            DataEncryption.encodeAssociatedData("another.db"),
        )

        // THEN
        assertTrue(decryptionResult is AppResult.Failure)
    }

    @Test
    fun `Given a missing key when plaintext is encrypted then encryption fails without creating a key`() {
        // GIVEN
        assertFalse(keys.contains(EncryptionKey.ACCOUNT_CREDENTIAL))

        // WHEN
        val encryptionResult = sut.encrypt(
            EncryptionKey.ACCOUNT_CREDENTIAL,
            "secret".encodeToByteArray(),
        )

        // THEN
        assertTrue(encryptionResult is AppResult.Failure)
        assertFalse(keys.contains(EncryptionKey.ACCOUNT_CREDENTIAL))
    }

    @Test
    fun `Given an invalid encrypted header when decrypted then a storage AppError is returned`() {
        // GIVEN
        val invalidPayload = ByteArrayOutputStream().apply {
            DataOutputStream(this).use { header ->
                header.writeInt(0)
                header.writeByte(1)
                header.writeInt(12)
            }
        }

        // WHEN
        val decryptionResult = sut.decrypt(
            EncryptionKey.APK_FILE,
            Base64.getEncoder().encodeToString(invalidPayload.toByteArray()),
        )

        // THEN
        assertTrue(decryptionResult is AppResult.Failure)
        assertTrue((decryptionResult as AppResult.Failure).error.diagnosticMessage.contains("header"))
    }

    @Test
    fun `Given keys for every encrypted boundary when all keys are deleted then none remain`() {
        // GIVEN
        EncryptionKey.entries.forEach(keys::createIfMissing)

        // WHEN
        val keyDeletionResult = sut.deleteAllKeys()

        // THEN
        assertTrue(keyDeletionResult is AppResult.Success)
        EncryptionKey.entries.forEach { key -> assertFalse(keys.contains(key)) }
    }
}
