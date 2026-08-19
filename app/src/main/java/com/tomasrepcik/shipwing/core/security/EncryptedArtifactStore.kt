package com.tomasrepcik.shipwing.core.security

import android.content.Context
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.appResultOf
import com.tomasrepcik.shipwing.core.security.model.ArtifactKey
import com.tomasrepcik.shipwing.core.security.model.StoredArtifact
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

class EncryptedArtifactStore(
    context: Context,
    private val wrappingCipher: KeystoreCipher,
) {
    private val directory = File(context.filesDir, ARTIFACT_DIRECTORY).apply { mkdirs() }
    private val artifactCrypto = ArtifactCrypto()

    suspend fun write(
        key: ArtifactKey,
        input: InputStream,
        onProgress: suspend (Long) -> Unit,
    ): AppResult<StoredArtifact> {
        val target = artifactFile(key)
        val partial = partialArtifactFile(key)
        val fileKey = ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes)
        val wrappedKey = wrappingCipher.encrypt(
            KeystoreCipher.ARTIFACT_ALIAS,
            fileKey,
            key.metadata.associatedData(),
        )
        if (wrappedKey is AppResult.Failure) {
            fileKey.fill(0)
            return wrappedKey
        }
        wrappedKey as AppResult.Success
        val writeRequest = ArtifactWriteRequest(key, target, partial, fileKey, wrappedKey.value)
        return writeEncryptedArtifact(writeRequest, input, onProgress)
            .also { result ->
                fileKey.fill(0)
                if (result is AppResult.Failure) partial.delete()
            }
    }

    fun open(key: ArtifactKey): AppResult<InputStream> {
        val inputResult = appResultOf(::storageError) {
            DataInputStream(BufferedInputStream(artifactFile(key).inputStream()))
        }
        if (inputResult is AppResult.Failure) return inputResult
        val input = (inputResult as AppResult.Success).value
        val headerResult = appResultOf(::storageError) { ArtifactHeader.readFrom(input) }
        if (headerResult is AppResult.Failure) {
            input.close()
            return headerResult
        }
        val header = (headerResult as AppResult.Success).value
        return when (
            val decryptedKey = wrappingCipher.decrypt(
                KeystoreCipher.ARTIFACT_ALIAS,
                header.wrappedKey,
                key.metadata.associatedData(),
            )
        ) {
            is AppResult.Failure -> decryptedKey.also { input.close() }
            is AppResult.Success -> openDecryptedStream(input, decryptedKey.value, header.nonce)
        }
    }

    fun delete(key: ArtifactKey): AppResult<Unit> = appResultOf(::storageError) {
        val file = artifactFile(key)
        if (file.exists()) check(file.delete()) { "Unable to delete encrypted artifact" }
    }

    fun clear(): AppResult<Unit> = appResultOf(::storageError) {
        directory.listFiles().orEmpty().forEach { file ->
            check(file.delete()) { "Unable to erase encrypted artifact" }
        }
        check(wrappingCipher.deleteKey(KeystoreCipher.ARTIFACT_ALIAS) is AppResult.Success) {
            "Unable to erase artifact encryption key"
        }
    }

    private suspend fun writeEncryptedArtifact(
        request: ArtifactWriteRequest,
        input: InputStream,
        onProgress: suspend (Long) -> Unit,
    ): AppResult<StoredArtifact> = appResultOf(::storageError) {
        val digest = MessageDigest.getInstance(DIGEST_ALGORITHM)
        var total = 0L
        DataOutputStream(BufferedOutputStream(request.partial.outputStream())).use { output ->
            val encryption = artifactCrypto.createEncryptingStream(output, request.fileKey)
            ArtifactHeader(request.wrappedKey, encryption.nonce).writeTo(output)
            encryption.stream.use { encrypted ->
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
        check(request.partial.renameTo(request.target)) { "Unable to finalize encrypted artifact" }
        StoredArtifact(request.key, digest.digest().toHex(), total)
    }

    private fun openDecryptedStream(
        input: DataInputStream,
        key: ByteArray,
        nonce: ByteArray,
    ): AppResult<InputStream> = appResultOf(::storageError) {
        artifactCrypto.createDecryptingStream(input, key, nonce)
    }.also { key.fill(0) }

    private fun artifactFile(key: ArtifactKey): File = File(directory, "${key.id.value}$ARTIFACT_SUFFIX")

    private fun partialArtifactFile(key: ArtifactKey): File =
        File(directory, "${key.id.value}$ARTIFACT_SUFFIX$PARTIAL_SUFFIX")

    private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
        String.format(Locale.ROOT, "%02x", byte)
    }

    private fun storageError(throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Encrypted artifact operation failed",
        cause = throwable,
    )

    private data class ArtifactWriteRequest(
        val key: ArtifactKey,
        val target: File,
        val partial: File,
        val fileKey: ByteArray,
        val wrappedKey: String,
    )

    private companion object {
        private const val ARTIFACT_DIRECTORY = "encrypted-apks"
        private const val ARTIFACT_SUFFIX = ".swa"
        private const val PARTIAL_SUFFIX = ".part"
        private const val DIGEST_ALGORITHM = "SHA-256"
        private const val KEY_BYTES = 32
        private const val BUFFER_BYTES = 64 * 1024
    }
}
