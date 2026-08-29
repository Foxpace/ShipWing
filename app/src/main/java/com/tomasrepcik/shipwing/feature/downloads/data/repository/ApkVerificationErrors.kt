package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.downloads.domain.model.APK_VERIFICATION_REASON_CONTEXT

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

internal fun apkVerificationExplanation(reason: String?): String? = apkVerificationExplanations[reason]

private val apkVerificationExplanations = mapOf(
    APK_REASON_EMPTY_SET to "The downloaded APK set is empty.",
    APK_REASON_FILE_AUTHENTICATION to "The encrypted APK could not be authenticated.",
    APK_REASON_SIGNATURE to "An APK has an invalid Android signature.",
    APK_REASON_PACKAGE_NAME to "The downloaded APK package name does not match the selected app.",
    APK_REASON_VERSION_CODE to "The downloaded APK version does not match the selected build.",
    APK_REASON_ANDROID_VERSION to "This build requires a newer Android version.",
    APK_REASON_BASE_APK to "The APK set does not contain exactly one base APK.",
    APK_REASON_DUPLICATE_SPLIT to "The APK set contains duplicate splits.",
    APK_REASON_DYNAMIC_FEATURE to "This build requires unsupported dynamic feature delivery.",
    APK_REASON_MISSING_SPLIT to "The APK set is missing a required split.",
    APK_REASON_DEVICE_ABI to "The APK set does not support this device's ABI.",
    APK_REASON_SPLIT_SIGNERS to "The APK splits are not signed consistently.",
    APK_REASON_GOOGLE_CERTIFICATE to "The APK signing certificate does not match Google Play metadata.",
    APK_REASON_INSTALLED_CERTIFICATE to
        "The APK signing certificate is incompatible with the installed app.",
    APK_REASON_SIZE_LIMIT to "The APK exceeds ShipWing's secure verification size limit.",
)
