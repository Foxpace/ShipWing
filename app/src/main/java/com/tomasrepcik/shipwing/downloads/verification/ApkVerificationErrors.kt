package com.tomasrepcik.shipwing.downloads.verification

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.downloads.APK_VERIFICATION_REASON_CONTEXT

internal const val APK_REASON_EMPTY_SET = "EMPTY_SET"
internal const val APK_REASON_FILE_AUTHENTICATION = "APK_FILE_AUTHENTICATION"
internal const val APK_REASON_SIGNATURE = "APK_SIGNATURE"
internal const val APK_REASON_PACKAGE_NAME = "PACKAGE_NAME"
internal const val APK_REASON_VERSION_CODE = "VERSION_CODE"
internal const val APK_REASON_ANDROID_VERSION = "ANDROID_VERSION"
internal const val APK_REASON_BASE_APK = "BASE_APK"
internal const val APK_REASON_DUPLICATE_SPLIT = "DUPLICATE_SPLIT"
internal const val APK_REASON_DYNAMIC_FEATURE = "DYNAMIC_FEATURE"
internal const val APK_REASON_MISSING_SPLIT = "MISSING_SPLIT"
internal const val APK_REASON_DEVICE_ABI = "DEVICE_ABI"
internal const val APK_REASON_SPLIT_SIGNERS = "SPLIT_SIGNERS"
internal const val APK_REASON_GOOGLE_CERTIFICATE = "GOOGLE_CERTIFICATE"
internal const val APK_REASON_INSTALLED_CERTIFICATE = "INSTALLED_CERTIFICATE"
internal const val APK_REASON_SIZE_LIMIT = "SIZE_LIMIT"

internal fun <T> createApkVerificationFailure(
    reason: String,
    cause: Throwable? = null,
): AppResult<T> = AppResult.Failure(createApkVerificationError(reason, cause))

internal fun createApkVerificationError(
    reason: String,
    cause: Throwable? = null,
): AppError = AppError(
    code = AppErrorCode.VALIDATION,
    diagnosticMessage = "APK set verification failed: $reason",
    cause = cause,
    context = mapOf(
        "operation" to "apkVerification",
        APK_VERIFICATION_REASON_CONTEXT to reason,
    ),
)
