package com.tomasrepcik.shipwing.platform.network

import java.io.IOException
import com.tomasrepcik.shipwing.platform.AppResult
import retrofit2.HttpException
import retrofit2.Response

internal fun <T> Response<T>.googleBodyResult(operation: String): AppResult<T> {
    if (!isSuccessful) return AppResult.Failure(HttpException(this).toNetworkError(operation))
    val responseBody = body()
        ?: return AppResult.Failure(EmptyGoogleResponseException(code()).toNetworkError(operation))
    return AppResult.Success(responseBody)
}

internal class EmptyGoogleResponseException(val httpStatus: Int) : IOException("Google returned no response body")
