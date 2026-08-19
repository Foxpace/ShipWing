package com.tomasrepcik.shipwing.core.common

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

fun AppError.userMessage(): String = when (code) {
    AppErrorCode.NETWORK -> "Network unavailable. Cached data is still available."
    AppErrorCode.TIMEOUT -> "The request timed out. Please try again."
    AppErrorCode.UNAUTHORIZED -> "This account needs to be connected again."
    AppErrorCode.FORBIDDEN -> "This account does not have access to that item."
    AppErrorCode.NOT_FOUND -> "The requested build is no longer available."
    AppErrorCode.VALIDATION -> "The supplied information is not valid."
    AppErrorCode.CONFLICT -> "The operation conflicts with the installed application."
    AppErrorCode.STORAGE -> "Secure local storage is unavailable."
    AppErrorCode.UNKNOWN -> "Something went wrong. Please try again."
}
