package com.tomasrepcik.shipwing.core.security

import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.R

class BiometricAuthenticator(
    private val activity: FragmentActivity,
) {
    fun authenticateToUnlock(
        onSuccess: () -> Unit,
        onFailure: (AppError) -> Unit,
    ) {
        authenticate(
            title = activity.getString(R.string.privacy_unlock_title),
            subtitle = activity.getString(R.string.privacy_unlock_subtitle),
            onSuccess = onSuccess,
            onFailure = onFailure,
        )
    }

    fun authenticateForPrivacyLockChange(
        onSuccess: () -> Unit,
        onFailure: (AppError) -> Unit,
    ) {
        authenticate(
            title = activity.getString(R.string.privacy_settings_authentication_title),
            subtitle = activity.getString(R.string.privacy_settings_authentication_subtitle),
            onSuccess = onSuccess,
            onFailure = onFailure,
        )
    }

    private fun authenticate(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (AppError) -> Unit,
    ) {
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onFailure(
                        AppError(
                            code = AppErrorCode.UNAUTHORIZED,
                            diagnosticMessage = "Privacy authentication failed",
                            context = mapOf("biometricErrorCode" to errorCode.toString()),
                        ),
                    )
                }
            },
        )

        prompt.authenticate(createPromptInfo(title, subtitle))
    }

    private fun createPromptInfo(title: String, subtitle: String): BiometricPrompt.PromptInfo {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

        return BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    setAllowedAuthenticators(authenticators)
                } else {
                    @Suppress("DEPRECATION")
                    setDeviceCredentialAllowed(true)
                }
            }.build()
    }
}
