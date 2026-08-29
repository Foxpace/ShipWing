package com.tomasrepcik.shipwing.feature.accounts.data.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.model.createCredentialValidationFailure
import java.nio.charset.StandardCharsets

internal class AccountCredentialCodec {
    fun decodeServiceAccount(encoded: String): AppResult<AccountCredential.ServiceAccount> =
        when (val credential = decode(encoded)) {
            is AppResult.Success -> if (credential.value is AccountCredential.ServiceAccount) {
                AppResult.Success(credential.value)
            } else {
                createCredentialValidationFailure("Credential type must be service_account")
            }
            is AppResult.Failure -> credential
        }

    fun createGoogle(email: String, accessToken: String): AppResult<AccountCredential.GoogleOAuth> {
        val googleCredential = AccountCredential.GoogleOAuth(email, accessToken)
        return when (val validationResult = googleCredential.validate()) {
            is AppResult.Success -> AppResult.Success(googleCredential)
            is AppResult.Failure -> validationResult
        }
    }

    fun decode(bytes: ByteArray): AppResult<AccountCredential> =
        decode(String(bytes, StandardCharsets.UTF_8)).also { bytes.fill(0) }

    private fun decode(encoded: String): AppResult<AccountCredential> = AccountCredential.decode(encoded)
}
