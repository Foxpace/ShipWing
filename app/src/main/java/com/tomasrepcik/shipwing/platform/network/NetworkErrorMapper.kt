package com.tomasrepcik.shipwing.platform.network

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import java.io.IOException
import java.net.SocketTimeoutException
import retrofit2.HttpException

fun Throwable.toNetworkError(operation: String): AppError = mapNetworkError(operation).let { error ->
    error.copy(context = error.context + ("operation" to operation))
}

private fun Throwable.mapNetworkError(operation: String): AppError = when (this) {
    is EmptyGoogleResponseException -> AppError(
        AppErrorCode.NETWORK,
        "Google returned no response body",
        this,
        context = mapOf("httpStatus" to httpStatus.toString(), "responseReason" to "EMPTY_BODY"),
        isRetryable = true,
    )
    is SocketTimeoutException -> AppError(AppErrorCode.TIMEOUT, "$operation timed out", this, isRetryable = true)
    is IOException -> AppError(AppErrorCode.NETWORK, "$operation failed due to network I/O", this, isRetryable = true)
    is HttpException -> AppError(
        code = mapResponseCode(code()),
        diagnosticMessage = "$operation failed with HTTP ${code()}",
        cause = this,
        context = mapOf("httpStatus" to code().toString(), "operation" to operation) + googleErrorContext(),
        isRetryable = code() == TOO_MANY_REQUESTS || code() >= SERVER_ERROR,
    )
    else -> AppError(AppErrorCode.UNKNOWN, "$operation failed", this)
}

private fun mapResponseCode(status: Int): AppErrorCode = when (status) {
    UNAUTHORIZED -> AppErrorCode.UNAUTHORIZED
    FORBIDDEN -> AppErrorCode.FORBIDDEN
    NOT_FOUND -> AppErrorCode.NOT_FOUND
    CONFLICT -> AppErrorCode.CONFLICT
    else -> if (status >= SERVER_ERROR) AppErrorCode.NETWORK else AppErrorCode.UNKNOWN
}

private const val UNAUTHORIZED = 401
private const val FORBIDDEN = 403
private const val NOT_FOUND = 404
private const val CONFLICT = 409
private const val TOO_MANY_REQUESTS = 429
private const val SERVER_ERROR = 500
