package com.tomasrepcik.shipwing.core.security

import android.content.Context
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.appResultOf
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class ArtifactMetadata(
    val accountId: String,
    val packageName: String,
    val versionCode: Long,
    val expectedDigest: String,
) {
    fun associatedData(): ByteArray = KeystoreCipher.aad(
        "$accountId|$packageName|$versionCode|$expectedDigest",
    )
}

data class StoredArtifact(
    val fileName: String,
    val sha256Digest: String,
    val plaintextBytes: Long,
)

class EncryptedArtifactStore(
    context: Context,
    private val wrappingCipher: KeystoreCipher,
) {
    private val directory = File(context.filesDir, ARTIFACT_DIRECTORY).apply { mkdirs() }

    suspend fun write(
        fileName: String,
        metadata: ArtifactMetadata,
        input: InputStream,
        onProgress: suspend (Long) -> Unit,
    ): AppResult<StoredArtifact> {
        val target = safeFile(fileName)
        val partial = safeFile("$fileName$PARTIAL_SUFFIX")
        val fileKey = ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes)
        val wrapped = wrappingCipher.encrypt(
            KeystoreCipher.ARTIFACT_ALIAS,
            fileKey,
            metadata.associatedData(),
        )
        if (wrapped is AppResult.Failure) {
            fileKey.fill(0)
            return wrapped
        }
        wrapped as AppResult.Success
        return appResultOf(::storageError) {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(fileKey, KEY_ALGORITHM))
            val digest = MessageDigest.getInstance(DIGEST_ALGORITHM)
            var total = 0L
            DataOutputStream(BufferedOutputStream(partial.outputStream())).use { output ->
                output.writeInt(MAGIC)
                output.writeByte(FORMAT_VERSION)
                output.writeUTF(wrapped.value)
                output.writeInt(cipher.iv.size)
                output.write(cipher.iv)
                CipherOutputStream(output, cipher).use { encrypted ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    var count = input.read(buffer)
                    while (count >= 0) {
                        if (count > 0) {
                            encrypted.write(buffer, 0, count)
                            digest.update(buffer, 0, count)
                            total += count
                            onProgress(total)
                        }
                        count = input.read(buffer)
                    }
                }
            }
            check(partial.renameTo(target)) { "Unable to finalize encrypted artifact" }
            StoredArtifact(target.name, digest.digest().toHex(), total)
        }.also { result ->
            fileKey.fill(0)
            if (result is AppResult.Failure) partial.delete()
        }
    }

    @Suppress("TooGenericExceptionCaught")
    fun open(fileName: String, metadata: ArtifactMetadata): AppResult<InputStream> = appResultOf(::storageError) {
        val input = DataInputStream(BufferedInputStream(safeFile(fileName).inputStream()))
        try {
            require(input.readInt() == MAGIC) { "Encrypted artifact header is invalid" }
            require(input.readByte().toInt() == FORMAT_VERSION) { "Encrypted artifact version is unsupported" }
            val wrappedKey = input.readUTF()
            val nonceSize = input.readInt()
            require(nonceSize in MIN_NONCE_BYTES..MAX_NONCE_BYTES) { "Encrypted artifact nonce is invalid" }
            val nonce = ByteArray(nonceSize).also(input::readFully)
            val key = when (
                val result = wrappingCipher.decrypt(
                    KeystoreCipher.ARTIFACT_ALIAS,
                    wrappedKey,
                    metadata.associatedData(),
                )
            ) {
                is AppResult.Success -> result.value
                is AppResult.Failure -> throw ArtifactDecryptionException(
                    result.error.diagnosticMessage,
                    result.error.cause,
                )
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(key, KEY_ALGORITHM),
                GCMParameterSpec(GCM_TAG_BITS, nonce),
            )
            key.fill(0)
            CipherInputStream(input, cipher)
        } catch (exception: Exception) {
            input.close()
            throw exception
        }
    }

    fun delete(fileName: String): AppResult<Unit> = appResultOf(::storageError) {
        val file = safeFile(fileName)
        if (file.exists()) check(file.delete()) { "Unable to delete encrypted artifact" }
    }

    fun clear(): AppResult<Unit> = appResultOf(::storageError) {
        directory.listFiles().orEmpty().forEach { file ->
            check(file.delete()) { "Unable to erase encrypted artifact" }
        }
        wrappingCipher.deleteKey(KeystoreCipher.ARTIFACT_ALIAS).let { result ->
            check(result is AppResult.Success) { "Unable to erase artifact encryption key" }
        }
    }

    private fun safeFile(fileName: String): File {
        require(fileName.matches(SAFE_FILE_PATTERN)) { "Unsafe artifact file name" }
        return File(directory, fileName)
    }

    private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
        String.format(Locale.ROOT, "%02x", byte)
    }

    private fun storageError(throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Encrypted artifact operation failed",
        cause = throwable,
    )

    private class ArtifactDecryptionException(
        message: String,
        cause: Throwable?,
    ) : IllegalStateException(message, cause)

    companion object {
        private const val ARTIFACT_DIRECTORY = "encrypted-apks"
        private const val PARTIAL_SUFFIX = ".part"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_ALGORITHM = "AES"
        private const val DIGEST_ALGORITHM = "SHA-256"
        private const val MAGIC = 0x53574150
        private const val FORMAT_VERSION = 1
        private const val KEY_BYTES = 32
        private const val GCM_TAG_BITS = 128
        private const val BUFFER_BYTES = 64 * 1024
        private const val MIN_NONCE_BYTES = 12
        private const val MAX_NONCE_BYTES = 32
        private val SAFE_FILE_PATTERN = Regex("^[a-zA-Z0-9._-]+$")
    }
}
