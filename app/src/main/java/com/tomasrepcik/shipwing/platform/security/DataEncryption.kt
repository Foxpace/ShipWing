package com.tomasrepcik.shipwing.platform.security

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runAsAppResult
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class DataEncryption(
    private val encryptionKeyProvider: EncryptionKeyProvider,
) {
    fun createKeyIfMissing(key: EncryptionKey): AppResult<Unit> =
        runAsAppResult(::mapEncryptedDataStorageError) {
            encryptionKeyProvider.createIfMissing(key)
        }

    fun encrypt(
        key: EncryptionKey,
        plaintext: ByteArray,
        associatedData: ByteArray = byteArrayOf(),
    ): AppResult<String> {
        val payload = ByteArrayOutputStream()
        val encryptingStreamResult = createEncryptingStream(payload, key, associatedData)
        if (encryptingStreamResult is AppResult.Failure) return encryptingStreamResult

        return runAsAppResult(::mapEncryptedDataStorageError) {
            (encryptingStreamResult as AppResult.Success).value.use { encrypted -> encrypted.write(plaintext) }
            Base64.getEncoder().encodeToString(payload.toByteArray())
        }
    }

    fun decrypt(
        key: EncryptionKey,
        encodedPayload: String,
        associatedData: ByteArray = byteArrayOf(),
    ): AppResult<ByteArray> {
        val encryptedPayloadResult = runAsAppResult(::mapEncryptedDataStorageError) {
            Base64.getDecoder().decode(encodedPayload)
        }
        if (encryptedPayloadResult is AppResult.Failure) return encryptedPayloadResult

        val encryptedPayload = (encryptedPayloadResult as AppResult.Success).value
        val decryptionStreamResult = createDecryptingStream(
            ByteArrayInputStream(encryptedPayload),
            key,
            associatedData,
        )
        if (decryptionStreamResult is AppResult.Failure) return decryptionStreamResult

        return runAsAppResult(::mapEncryptedDataStorageError) {
            (decryptionStreamResult as AppResult.Success).value.use(InputStream::readBytes)
        }
    }

    fun deleteKey(key: EncryptionKey): AppResult<Unit> = runAsAppResult(::mapEncryptedDataStorageError) {
        encryptionKeyProvider.delete(key)
    }

    fun deleteAllKeys(): AppResult<Unit> = runAsAppResult(::mapEncryptedDataStorageError) {
        EncryptionKey.entries.forEach(encryptionKeyProvider::delete)
    }

    internal fun createEncryptingStream(
        output: OutputStream,
        key: EncryptionKey,
        associatedData: ByteArray = byteArrayOf(),
    ): AppResult<OutputStream> {
        val encryptionKeyResult = existingEncryptionKey(key)
        if (encryptionKeyResult is AppResult.Failure) return encryptionKeyResult

        return runAsAppResult(::mapEncryptedDataStorageError) {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, (encryptionKeyResult as AppResult.Success).value)
            cipher.updateAAD(associatedData)

            DataOutputStream(output).apply {
                writeInt(PAYLOAD_MAGIC)
                writeByte(PAYLOAD_VERSION)
                writeInt(cipher.iv.size)
                write(cipher.iv)
                flush()
            }

            CipherOutputStream(output, cipher)
        }
    }

    internal fun createDecryptingStream(
        input: InputStream,
        key: EncryptionKey,
        associatedData: ByteArray = byteArrayOf(),
    ): AppResult<InputStream> {
        return when (val encryptedPayloadHeaderResult = readEncryptedPayloadHeader(input)) {
            is AppResult.Failure -> encryptedPayloadHeaderResult
            is AppResult.Success -> decryptValidatedPayload(
                input = input,
                header = encryptedPayloadHeaderResult.value,
                key = key,
                associatedData = associatedData,
            )
        }
    }

    private fun readEncryptedPayloadHeader(input: InputStream): AppResult<EncryptedPayloadHeader> =
        runAsAppResult(
            { cause -> createEncryptedPayloadError("Encrypted payload header could not be read", cause) },
        ) {
            val encryptedPayloadHeaderInput = DataInputStream(input)
            EncryptedPayloadHeader(
                input = encryptedPayloadHeaderInput,
                magic = encryptedPayloadHeaderInput.readInt(),
                version = encryptedPayloadHeaderInput.readByte().toInt(),
                nonceSize = encryptedPayloadHeaderInput.readInt(),
            )
        }

    private fun decryptValidatedPayload(
        input: InputStream,
        header: EncryptedPayloadHeader,
        key: EncryptionKey,
        associatedData: ByteArray,
    ): AppResult<InputStream> {
        val headerError = findEncryptedPayloadHeaderError(header)
        if (headerError != null) return AppResult.Failure(headerError)

        return when (val encryptionKeyResult = existingEncryptionKey(key)) {
            is AppResult.Failure -> encryptionKeyResult
            is AppResult.Success -> createDecryptionStream(
                input = input,
                header = header,
                secretKey = encryptionKeyResult.value,
                associatedData = associatedData,
            )
        }
    }

    private fun existingEncryptionKey(key: EncryptionKey): AppResult<SecretKey> {
        val encryptionKeyResult = runAsAppResult(::mapEncryptedDataStorageError) {
            encryptionKeyProvider.existing(key)
        }
        if (encryptionKeyResult is AppResult.Failure) return encryptionKeyResult

        val secretKey =
            (encryptionKeyResult as AppResult.Success).value ?: return AppResult.Failure(
                createMissingEncryptionKeyError()
            )

        return AppResult.Success(secretKey)
    }

    private fun createDecryptionStream(
        input: InputStream,
        header: EncryptedPayloadHeader,
        secretKey: SecretKey,
        associatedData: ByteArray,
    ): AppResult<InputStream> = runAsAppResult(::mapEncryptedDataStorageError) {
        val nonce = ByteArray(header.nonceSize).also(header.input::readFully)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(associatedData)

        BufferedDecryptionStream(input, cipher)
    }

    companion object {
        fun encodeAssociatedData(value: String): ByteArray = value.toByteArray(StandardCharsets.UTF_8)
    }
}

private data class EncryptedPayloadHeader(
    val input: DataInputStream,
    val magic: Int,
    val version: Int,
    val nonceSize: Int,
)

private fun findEncryptedPayloadHeaderError(header: EncryptedPayloadHeader): AppError? = when {
    header.magic != PAYLOAD_MAGIC -> createEncryptedPayloadError("Encrypted payload header is invalid")
    header.version != PAYLOAD_VERSION -> createEncryptedPayloadError("Encrypted payload version is unsupported")
    header.nonceSize !in MIN_NONCE_BYTES..MAX_NONCE_BYTES ->
        createEncryptedPayloadError("Encrypted payload nonce is invalid")
    else -> null
}

private fun createEncryptedPayloadError(message: String, cause: Throwable? = null) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = message,
    cause = cause,
    context = mapOf(ENCRYPTED_PAYLOAD_CORRUPTION_CONTEXT to true.toString()),
)

private fun createMissingEncryptionKeyError(cause: Throwable? = null) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Secure key is missing or invalidated",
    cause = cause,
)

private fun mapEncryptedDataStorageError(cause: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Encrypted data operation failed",
    cause = cause,
)

internal const val ENCRYPTED_PAYLOAD_CORRUPTION_CONTEXT = "encryptedPayloadCorruption"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val PAYLOAD_MAGIC = 0x5357454E
private const val PAYLOAD_VERSION = 1
private const val MIN_NONCE_BYTES = 12
private const val MAX_NONCE_BYTES = 32
private const val GCM_TAG_BITS = 128
