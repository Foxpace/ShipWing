package com.tomasrepcik.shipwing.core.security

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.appResultOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.spec.GCMParameterSpec

class DataEncryption(
    private val keys: EncryptionKeyProvider,
) {
    fun encrypt(
        key: EncryptionKey,
        plaintext: ByteArray,
        associatedData: ByteArray = byteArrayOf(),
    ): AppResult<String> = appResultOf(::storageError) {
        val payload = ByteArrayOutputStream()
        encryptingStream(payload, key, associatedData).use { encrypted -> encrypted.write(plaintext) }
        Base64.getEncoder().encodeToString(payload.toByteArray())
    }

    fun decrypt(
        key: EncryptionKey,
        encodedPayload: String,
        associatedData: ByteArray = byteArrayOf(),
    ): AppResult<ByteArray> = appResultOf(::storageError) {
        val payload = Base64.getDecoder().decode(encodedPayload)
        decryptingStream(ByteArrayInputStream(payload), key, associatedData).use(InputStream::readBytes)
    }

    fun deleteKey(key: EncryptionKey): AppResult<Unit> = appResultOf(::storageError) { keys.delete(key) }

    fun deleteAllKeys(): AppResult<Unit> = appResultOf(::storageError) {
        EncryptionKey.entries.forEach(keys::delete)
    }

    internal fun encryptingStream(
        output: OutputStream,
        key: EncryptionKey,
        associatedData: ByteArray = byteArrayOf(),
    ): OutputStream {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keys.getOrCreate(key))
        cipher.updateAAD(associatedData)
        DataOutputStream(output).apply {
            writeInt(PAYLOAD_MAGIC)
            writeByte(PAYLOAD_VERSION)
            writeInt(cipher.iv.size)
            write(cipher.iv)
            flush()
        }
        return CipherOutputStream(output, cipher)
    }

    internal fun decryptingStream(
        input: InputStream,
        key: EncryptionKey,
        associatedData: ByteArray = byteArrayOf(),
    ): InputStream {
        val header = DataInputStream(input)
        require(header.readInt() == PAYLOAD_MAGIC) { "Encrypted payload header is invalid" }
        require(header.readByte().toInt() == PAYLOAD_VERSION) { "Encrypted payload version is unsupported" }
        val nonceSize = header.readInt()
        require(nonceSize in MIN_NONCE_BYTES..MAX_NONCE_BYTES) { "Encrypted payload nonce is invalid" }
        val nonce = ByteArray(nonceSize).also(header::readFully)
        val secretKey = keys.existing(key) ?: error("Secure key is missing or invalidated")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(associatedData)
        return CipherInputStream(input, cipher)
    }

    private fun storageError(throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Encrypted data operation failed",
        cause = throwable,
    )

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PAYLOAD_MAGIC = 0x5357454E
        private const val PAYLOAD_VERSION = 1
        private const val MIN_NONCE_BYTES = 12
        private const val MAX_NONCE_BYTES = 32
        private const val GCM_TAG_BITS = 128

        fun associatedData(value: String): ByteArray = value.toByteArray(StandardCharsets.UTF_8)
    }
}
