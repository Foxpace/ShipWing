package com.tomasrepcik.shipwing.core.common

import com.tomasrepcik.shipwing.R
import java.util.concurrent.CancellationException

@Suppress("AbstractClassCanBeInterface")
sealed class AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>()

    data class Failure(val error: AppError) : AppResult<Nothing>() {
        init {
            AppDiagnostics.error(error)
        }
    }
}

data class AppError(
    val code: AppErrorCode,
    val diagnosticMessage: String,
    val cause: Throwable? = null,
    val context: Map<String, String> = emptyMap(),
    val isRetryable: Boolean = false,
)

enum class AppErrorCode {
    NETWORK,
    TIMEOUT,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    VALIDATION,
    CONFLICT,
    STORAGE,
    UNKNOWN,
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(value))
    is AppResult.Failure -> this
}

@Suppress("TooGenericExceptionCaught")
inline fun <T> appResultOf(
    error: (Throwable) -> AppError,
    block: () -> T,
): AppResult<T> = try {
    AppResult.Success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (throwable: Exception) {
    AppResult.Failure(error(throwable))
}

@Suppress("TooGenericExceptionCaught")
suspend inline fun <T> suspendAppResultOf(
    error: (Throwable) -> AppError,
    crossinline block: suspend () -> T,
): AppResult<T> = try {
    AppResult.Success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (throwable: Exception) {
    AppResult.Failure(error(throwable))
}

fun AppError.userMessage(): UiText = uiText(
    when (code) {
        AppErrorCode.NETWORK -> R.string.error_network
        AppErrorCode.TIMEOUT -> R.string.error_timeout
        AppErrorCode.UNAUTHORIZED -> R.string.error_unauthorized
        AppErrorCode.FORBIDDEN -> R.string.error_forbidden
        AppErrorCode.NOT_FOUND -> R.string.error_not_found
        AppErrorCode.VALIDATION -> R.string.error_validation
        AppErrorCode.CONFLICT -> R.string.error_conflict
        AppErrorCode.STORAGE -> R.string.error_storage
        AppErrorCode.UNKNOWN -> R.string.error_unknown
    },
)
