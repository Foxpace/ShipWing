package com.tomasrepcik.shipwing.core.security

import android.content.Context
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runAsAppResult
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileKey
import com.tomasrepcik.shipwing.core.security.model.StoredApkFile
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale

class StoredApkFileStore(
    context: Context,
    private val dataEncryption: DataEncryption,
) {
    private val localApkDirectory = File(context.filesDir, APK_DIRECTORY).apply { mkdirs() }

    suspend fun write(
        storedApkFileKey: StoredApkFileKey,
        remoteApkInput: InputStream,
        onProgress: suspend (Long) -> Unit,
    ): AppResult<StoredApkFile> {
        val keyPreparationResult = prepareApkFileEncryptionKey()
        if (keyPreparationResult is AppResult.Failure) return keyPreparationResult

        val finalApkFile = localApkDirectory.apkFile(storedApkFileKey)
        val partialApkFile = localApkDirectory.partialApkFile(storedApkFileKey)

        return try {
            writeApkFile(
                storedApkFileKey,
                finalApkFile,
                partialApkFile,
                remoteApkInput,
                onProgress,
            )
        } finally {
            partialApkFile.delete()
        }
    }

    fun <T> read(
        storedApkFileKey: StoredApkFileKey,
        readPlaintext: (InputStream) -> AppResult<T>,
    ): AppResult<T> {
        val localApkFile = localApkDirectory.apkFile(storedApkFileKey)
        val encryptedApkInputResult = runAsAppResult(::mapStorageError) {
            BufferedInputStream(localApkFile.inputStream())
        }
        if (encryptedApkInputResult is AppResult.Failure) return encryptedApkInputResult

        val encryptedApkInput = (encryptedApkInputResult as AppResult.Success).value
        val decryptionStreamResult = dataEncryption.createDecryptingStream(
            encryptedApkInput,
            EncryptionKey.APK_FILE,
            storedApkFileKey.metadata.encodeAssociatedData(),
        )
        if (decryptionStreamResult is AppResult.Failure) {
            runCatching(encryptedApkInput::close)
            return discardFileWhenPayloadIsCorrupt(storedApkFileKey, decryptionStreamResult)
        }

        val decryptedApkInput = CorruptionRemovingInputStream(
            delegate = (decryptionStreamResult as AppResult.Success).value,
            removeCorruptedFile = { cause -> removeCorruptedFile(localApkFile, cause) },
        )
        return when (
            val plaintextReadResult = runAsAppResult(::mapStorageError) {
                decryptedApkInput.use(readPlaintext)
            }
        ) {
            is AppResult.Success -> plaintextReadResult.value
            is AppResult.Failure -> plaintextReadResult
        }
    }

    fun delete(storedApkFileKey: StoredApkFileKey): AppResult<Unit> = runAsAppResult(::mapStorageError) {
        val localApkFile = localApkDirectory.apkFile(storedApkFileKey)
        if (localApkFile.exists()) {
            if (!localApkFile.delete()) {
                return AppResult.Failure(createApkFileStorageError("Unable to delete encrypted APK file"))
            }
        }
    }

    fun clear(): AppResult<Unit> = runAsAppResult(::mapStorageError) {
        val localApkFiles = localApkDirectory.listFiles()
            ?: return AppResult.Failure(createApkFileStorageError("Unable to inspect encrypted APK files"))
        localApkFiles.forEach { localApkFile ->
            if (!localApkFile.delete()) {
                return AppResult.Failure(createApkFileStorageError("Unable to erase encrypted APK file"))
            }
        }

        val encryptionKeyDeletionResult = dataEncryption.deleteKey(EncryptionKey.APK_FILE)
        if (encryptionKeyDeletionResult is AppResult.Failure) return encryptionKeyDeletionResult
    }

    private fun prepareApkFileEncryptionKey(): AppResult<Unit> {
        val localApkFiles = localApkDirectory.listFiles()
            ?: return AppResult.Failure(createApkFileStorageError("Unable to inspect encrypted APK files"))
        return if (localApkFiles.isEmpty()) {
            dataEncryption.createKeyIfMissing(EncryptionKey.APK_FILE)
        } else {
            AppResult.Success(Unit)
        }
    }

    private fun discardFileWhenPayloadIsCorrupt(
        storedApkFileKey: StoredApkFileKey,
        failure: AppResult.Failure,
    ): AppResult.Failure {
        val payloadIsCorrupt = failure.error.context[ENCRYPTED_PAYLOAD_CORRUPTION_CONTEXT] == true.toString()
        if (!payloadIsCorrupt) return failure

        return when (val deletionResult = delete(storedApkFileKey)) {
            is AppResult.Success -> failure
            is AppResult.Failure -> deletionResult
        }
    }

    private fun removeCorruptedFile(localApkFile: File, cause: IOException) {
        if (localApkFile.exists() && !localApkFile.delete()) {
            cause.addSuppressed(IllegalStateException("Unable to delete corrupt encrypted APK file"))
        }
    }

    private suspend fun writeApkFile(
        storedApkFileKey: StoredApkFileKey,
        finalApkFile: File,
        partialApkFile: File,
        remoteApkInput: InputStream,
        onProgress: suspend (Long) -> Unit,
    ): AppResult<StoredApkFile> = runAsAppResult(::mapStorageError) {
        val plaintextDigest = MessageDigest.getInstance(DIGEST_ALGORITHM)
        var plaintextBytesWritten = 0L

        BufferedOutputStream(partialApkFile.outputStream()).use { partialFileOutput ->
            dataEncryption.createEncryptingStream(
                partialFileOutput,
                EncryptionKey.APK_FILE,
                storedApkFileKey.metadata.encodeAssociatedData(),
            ).use { encryptedApkOutput ->
                val readBuffer = ByteArray(BUFFER_BYTES)
                var bytesRead = remoteApkInput.read(readBuffer)
                while (bytesRead >= 0) {
                    if (bytesRead > 0) {
                        encryptedApkOutput.write(readBuffer, 0, bytesRead)
                        plaintextDigest.update(readBuffer, 0, bytesRead)
                        plaintextBytesWritten += bytesRead
                        onProgress(plaintextBytesWritten)
                    }
                    bytesRead = remoteApkInput.read(readBuffer)
                }
            }
        }

        if (!partialApkFile.renameTo(finalApkFile)) {
            return AppResult.Failure(createApkFileStorageError("Unable to finalize encrypted APK file"))
        }

        StoredApkFile(storedApkFileKey, plaintextDigest.digest().toHex(), plaintextBytesWritten)
    }

    private fun mapStorageError(throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Encrypted APK file operation failed",
        cause = throwable,
    )

    private fun createApkFileStorageError(message: String) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = message,
    )

}

private class CorruptionRemovingInputStream(
    delegate: InputStream,
    private val removeCorruptedFile: (IOException) -> Unit,
) : FilterInputStream(delegate) {
    override fun read(): Int = removeFileOnReadFailure { super.read() }

    override fun read(buffer: ByteArray): Int = removeFileOnReadFailure { super.read(buffer) }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        removeFileOnReadFailure { super.read(buffer, offset, length) }

    override fun close() {
        removeFileOnReadFailure { super.close() }
    }

    private inline fun <T> removeFileOnReadFailure(read: () -> T): T = try {
        read()
    } catch (exception: IOException) {
        removeCorruptedFile(exception)
        throw exception
    }
}

private fun File.apkFile(storedApkFileKey: StoredApkFileKey): File =
    File(this, "${storedApkFileKey.id.value}$APK_SUFFIX")

private fun File.partialApkFile(storedApkFileKey: StoredApkFileKey): File =
    File(this, "${storedApkFileKey.id.value}$APK_SUFFIX$PARTIAL_SUFFIX")

private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
    String.format(Locale.ROOT, "%02x", byte)
}

private const val APK_DIRECTORY = "encrypted-apks"
// ShipWing-owned encrypted stored APK format. Android does not define the .swa extension.
private const val APK_SUFFIX = ".swa"
private const val PARTIAL_SUFFIX = ".part"
private const val DIGEST_ALGORITHM = "SHA-256"
private const val BUFFER_BYTES = 64 * 1024
