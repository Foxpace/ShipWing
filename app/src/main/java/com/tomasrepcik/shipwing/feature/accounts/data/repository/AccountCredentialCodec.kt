package com.tomasrepcik.shipwing.feature.accounts.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import java.nio.charset.StandardCharsets

internal class AccountCredentialCodec {
    fun serviceAccount(encoded: String): AppResult<AccountCredential.ServiceAccount> =
        when (val credential = decode(encoded)) {
            is AppResult.Success -> if (credential.value is AccountCredential.ServiceAccount) {
                AppResult.Success(credential.value)
            } else {
                AppResult.Failure(validationError("Credential type must be service_account"))
            }
            is AppResult.Failure -> credential
        }

    fun google(email: String, accessToken: String): AppResult<AccountCredential.GoogleOAuth> =
        runCatching { AccountCredential.GoogleOAuth(email, accessToken).validated() }
            .fold(
                onSuccess = { AppResult.Success(it as AccountCredential.GoogleOAuth) },
                onFailure = { AppResult.Failure(validationError(it.message.orEmpty(), it)) },
            )

    fun decode(bytes: ByteArray): AppResult<AccountCredential> =
        decode(String(bytes, StandardCharsets.UTF_8)).also { bytes.fill(0) }

    private fun decode(encoded: String): AppResult<AccountCredential> = runCatching {
        AccountCredential.decode(encoded)
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Failure(validationError(it.message.orEmpty(), it)) },
    )

    private fun validationError(message: String, cause: Throwable? = null) = AppError(
        code = AppErrorCode.VALIDATION,
        diagnosticMessage = "Credential JSON failed structural validation: $message",
        cause = cause,
    )
}
