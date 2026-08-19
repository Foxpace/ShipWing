package com.tomasrepcik.shipwing.feature.downloads.data.repository

import android.content.Context
import android.os.Build
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.security.EncryptedArtifactStore
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import com.tomasrepcik.shipwing.feature.downloads.data.local.artifactKeys
import java.util.Locale

class ApkSetVerifier(
    context: Context,
    store: EncryptedArtifactStore,
) {
    private val inspector = ApkInspector(store)
    private val strategies: List<ApkVerificationStrategy> = listOf(
        ApkIdentityVerificationStrategy(),
        ApkSplitVerificationStrategy(),
        ApkSignerVerificationStrategy(context.applicationContext.packageManager),
    )

    fun verify(download: DownloadEntity): AppResult<Unit> {
        val keys = download.artifactKeys()
        if (keys.isEmpty()) return verificationFailure(ApkVerificationReason.EMPTY_SET)
        val apks = mutableListOf<VerifiedApk>()
        for (key in keys) {
            when (val inspected = inspector.inspect(key)) {
                is AppResult.Success -> apks += inspected.value
                is AppResult.Failure -> return inspected
            }
        }
        val context = ApkVerificationContext(
            download = download,
            apks = apks,
            sdkVersion = Build.VERSION.SDK_INT,
            deviceAbis = Build.SUPPORTED_ABIS.map { abi -> abi.lowercase(Locale.ROOT).replace('_', '-') }.toSet(),
        )
        val failure = strategies.firstNotNullOfOrNull { strategy -> strategy.verify(context) }
        return failure?.let(::verificationFailure) ?: AppResult.Success(Unit)
    }

    companion object {
        const val VERIFICATION_REASON_CONTEXT = "apkVerificationReason"
    }
}

internal fun <T> verificationFailure(
    reason: ApkVerificationReason,
    cause: Throwable? = null,
): AppResult<T> = AppResult.Failure(
    verificationError(reason, cause),
)

internal fun verificationError(
    reason: ApkVerificationReason,
    cause: Throwable? = null,
): AppError = AppError(
        code = AppErrorCode.VALIDATION,
        diagnosticMessage = "APK set verification failed: ${reason.name}",
        cause = cause,
        context = mapOf(
            "operation" to "apkVerification",
            ApkSetVerifier.VERIFICATION_REASON_CONTEXT to reason.name,
        ),
)
