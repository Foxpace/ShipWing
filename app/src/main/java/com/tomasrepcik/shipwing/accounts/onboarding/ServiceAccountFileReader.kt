package com.tomasrepcik.shipwing.accounts.onboarding

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.runAsAppResult
import java.io.InputStream
import kotlinx.coroutines.withContext

class ServiceAccountFileReader(
    private val openFile: (String) -> InputStream?,
    private val dispatchers: DispatchersProvider,
) {
    suspend fun read(fileReference: String): AppResult<String> = withContext(dispatchers.io) {
        val readAttempt = runAsAppResult(::fileReadError) {
            val stream = openFile(fileReference)
                ?: return@withContext AppResult.Failure(AppError(
                    AppErrorCode.NOT_FOUND, "Selected service account file is unavailable",
                ))
            readBoundedText(stream)
        }
        when (readAttempt) {
            is AppResult.Success -> readAttempt.value
            is AppResult.Failure -> readAttempt
        }
    }
}

private fun readBoundedText(stream: InputStream): AppResult<String> = stream.bufferedReader().use { reader ->
    val text = CharArray(MAX_FILE_CHARACTERS + 1)
    try {
        readCredentials(reader, text)
    } finally {
        text.fill('\u0000')
    }
}

private fun readCredentials(reader: java.io.Reader, text: CharArray): AppResult<String> {
    var count = 0
    while (count < text.size) {
        val read = reader.read(text, count, text.size - count)
        if (read < 0) break
        count += read
    }
    return if (count > MAX_FILE_CHARACTERS) {
        AppResult.Failure(AppError(AppErrorCode.VALIDATION, "Service account file is too large"))
    } else AppResult.Success(String(text, 0, count))
}

private fun fileReadError(cause: Throwable) = AppError(
    code = if (cause is SecurityException) AppErrorCode.FORBIDDEN else AppErrorCode.STORAGE,
    diagnosticMessage = "Unable to read the selected service account file",
    cause = cause,
    context = mapOf("operation" to "readServiceAccountFile"),
    isRetryable = true,
)

private const val MAX_FILE_CHARACTERS = 1024 * 1024
