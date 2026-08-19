package com.tomasrepcik.shipwing.core.security

import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode

class BiometricAuthenticator(
    private val activity: FragmentActivity,
) {
    fun authenticate(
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
        prompt.authenticate(promptInfo())
    }

    private fun promptInfo(): BiometricPrompt.PromptInfo {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock ShipWing")
            .setSubtitle("Use biometrics or your device screen lock")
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
