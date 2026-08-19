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
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

class ArtifactFileStore(
    context: Context,
    private val encryption: DataEncryption,
) {
    private val directory = File(context.filesDir, ARTIFACT_DIRECTORY).apply { mkdirs() }

    suspend fun write(
        key: ArtifactKey,
        input: InputStream,
        onProgress: suspend (Long) -> Unit,
    ): AppResult<StoredArtifact> {
        val target = artifactFile(key)
        val partial = partialArtifactFile(key)
        return writeArtifact(key, target, partial, input, onProgress)
            .also { result -> if (result is AppResult.Failure) partial.delete() }
    }

    fun open(key: ArtifactKey): AppResult<InputStream> = appResultOf(::storageError) {
        val input = BufferedInputStream(artifactFile(key).inputStream())
        runCatching {
            encryption.decryptingStream(input, EncryptionKey.ARTIFACT_FILE, key.metadata.associatedData())
        }.getOrElse { throwable ->
            input.close()
            throw throwable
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
        check(encryption.deleteKey(EncryptionKey.ARTIFACT_FILE) is AppResult.Success) {
            "Unable to erase artifact encryption key"
        }
    }

    private suspend fun writeArtifact(
        key: ArtifactKey,
        target: File,
        partial: File,
        input: InputStream,
        onProgress: suspend (Long) -> Unit,
    ): AppResult<StoredArtifact> = appResultOf(::storageError) {
        val digest = MessageDigest.getInstance(DIGEST_ALGORITHM)
        var total = 0L
        BufferedOutputStream(partial.outputStream()).use { output ->
            encryption.encryptingStream(output, EncryptionKey.ARTIFACT_FILE, key.metadata.associatedData())
                .use { encrypted ->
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
        StoredArtifact(key, digest.digest().toHex(), total)
    }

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

    private companion object {
        private const val ARTIFACT_DIRECTORY = "encrypted-apks"
        private const val ARTIFACT_SUFFIX = ".swa"
        private const val PARTIAL_SUFFIX = ".part"
        private const val DIGEST_ALGORITHM = "SHA-256"
        private const val BUFFER_BYTES = 64 * 1024
    }
}
