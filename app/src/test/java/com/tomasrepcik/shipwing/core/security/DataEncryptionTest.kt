package com.tomasrepcik.shipwing.core.security

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.test.InMemoryEncryptionKeyProvider
import java.io.ByteArrayOutputStream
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
    fun `Given plaintext and associated data when encrypted and decrypted then the plaintext round trips`() {
        // GIVEN
        val plaintext = "secret".encodeToByteArray()
        val associatedData = DataEncryption.associatedData("account")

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
        sut.encryptingStream(output, EncryptionKey.ARTIFACT_FILE).use { stream -> stream.write(plaintext) }

        // WHEN
        val decrypted = sut.decrypt(
            EncryptionKey.ARTIFACT_FILE,
            Base64.getEncoder().encodeToString(output.toByteArray()),
        )

        // THEN
        assertArrayEquals(plaintext, (decrypted as AppResult.Success).value)
    }

    @Test
    fun `Given different associated data when a payload is decrypted then authentication fails closed`() {
        // GIVEN
        val encrypted = sut.encrypt(
            EncryptionKey.DATABASE_PASSPHRASE,
            "passphrase".encodeToByteArray(),
            DataEncryption.associatedData("shipwing.db"),
        ) as AppResult.Success

        // WHEN
        val result = sut.decrypt(
            EncryptionKey.DATABASE_PASSPHRASE,
            encrypted.value,
            DataEncryption.associatedData("another.db"),
        )

        // THEN
        assertTrue(result is AppResult.Failure)
    }

    @Test
    fun `Given keys for every encrypted boundary when all keys are deleted then none remain`() {
        // GIVEN
        EncryptionKey.entries.forEach(keys::getOrCreate)

        // WHEN
        val result = sut.deleteAllKeys()

        // THEN
        assertTrue(result is AppResult.Success)
        EncryptionKey.entries.forEach { key -> assertFalse(keys.contains(key)) }
    }
}
