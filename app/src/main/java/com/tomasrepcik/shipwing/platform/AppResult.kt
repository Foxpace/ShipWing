package com.tomasrepcik.shipwing.platform

import com.tomasrepcik.shipwing.platform.AppLogger as l
import com.tomasrepcik.shipwing.R
import java.util.concurrent.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>

    data class Failure(val error: AppError) : AppResult<Nothing>
}

data class AppError(
    val code: AppErrorCode,
    val diagnosticMessage: String,
    val cause: Throwable? = null,
    val context: Map<String, String> = emptyMap(),
    val isRetryable: Boolean = false,
)

fun AppError.recordFailure(operation: String? = null) {
    val issue = toDiagnosticIssue(operation)
    l.e(issue)
    AppDiagnostics.record(issue)
}

fun <T> AppResult<T>.recordFailure(operation: String): AppResult<T> {
    if (this is AppResult.Failure) error.recordFailure(operation)
    return this
}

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

suspend inline fun <T, R> AppResult<T>.then(
    crossinline next: suspend (T) -> AppResult<R>,
): AppResult<R> = when (this) {
    is AppResult.Success -> next(value)
    is AppResult.Failure -> this
}

@Suppress("TooGenericExceptionCaught")
inline fun <T> runAsAppResult(
    error: (Throwable) -> AppError,
    block: () -> T,
): AppResult<T> = try {
    AppResult.Success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (throwable: Exception) {
    AppResult.Failure(error(throwable))
}

suspend inline fun <T> runSuspendAsAppResult(
    error: (Throwable) -> AppError,
    crossinline block: suspend () -> T,
): AppResult<T> = runAsAppResult(error) { block() }

suspend inline fun <T> runSuspendAsAppResult(
    error: AppError,
    crossinline block: suspend () -> T,
): AppResult<T> = runAsAppResult({ error.copy(cause = it) }) { block() }

fun <T> Flow<T>.asAppResult(error: AppError): Flow<AppResult<T>> =
    map<T, AppResult<T>> { value -> AppResult.Success(value) }
        .catch { failure ->
            if (failure is CancellationException) throw failure
            emit(AppResult.Failure(error.copy(cause = failure)))
        }

suspend fun <T> FlowCollector<AppResult<T>>.emitFailureOrThrowCancellation(
    throwable: Throwable,
    error: (Throwable) -> AppError,
) {
    if (throwable is CancellationException) throw throwable

    emit(AppResult.Failure(error(throwable)))
}

fun AppError.toUserMessage(): UiText {
    val message = when {
        context["cellularBlocked"] == "true" -> R.string.refresh_mobile_data_disabled
        context["installPermissionRequired"] == "true" -> R.string.install_source_required
        code == AppErrorCode.UNKNOWN && "googleStatusCode" in context -> R.string.google_sign_in_incomplete
        context["responseReason"] == "INSTALLER_TIMEOUT" -> R.string.error_installer_timeout
        else -> code.messageResource()
    }
    return createUiText(message)
}

private fun AppErrorCode.messageResource() = when (this) {
    AppErrorCode.NETWORK -> R.string.error_network
    AppErrorCode.TIMEOUT -> R.string.error_timeout
    AppErrorCode.UNAUTHORIZED -> R.string.error_unauthorized
    AppErrorCode.FORBIDDEN -> R.string.error_forbidden
    AppErrorCode.NOT_FOUND -> R.string.error_not_found
    AppErrorCode.VALIDATION -> R.string.error_validation
    AppErrorCode.CONFLICT -> R.string.error_conflict
    AppErrorCode.STORAGE -> R.string.error_storage
    AppErrorCode.UNKNOWN -> R.string.error_unknown
}
