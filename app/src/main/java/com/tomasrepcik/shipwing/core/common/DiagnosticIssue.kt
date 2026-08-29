package com.tomasrepcik.shipwing.core.common

data class DiagnosticIssue(
    val operation: String?,
    val code: AppErrorCode,
    val diagnosticMessage: String,
    val causeType: String?,
    val context: Map<String, String>,
    val isRetryable: Boolean,
)

internal fun AppError.toDiagnosticIssue(operation: String?) = DiagnosticIssue(
    operation = operation,
    code = code,
    diagnosticMessage = diagnosticMessage,
    causeType = cause?.javaClass?.simpleName,
    context = context.filterKeys(SAFE_CONTEXT_KEYS::contains).toMap(),
    isRetryable = isRetryable,
)

internal fun DiagnosticIssue.message(): String = buildString {
    append(ERROR_PREFIX)
    operation?.let { append(" operation=").append(it) }
    append(" code=").append(code.name)
    append(" retryable=").append(isRetryable)
    append(" diagnostic=\"").append(diagnosticMessage).append('"')
    causeType?.let { append(" cause=").append(it) }
    if (context.isNotEmpty()) append(" context=").append(context)
}

private const val ERROR_PREFIX = "[SHIPWING_ERROR]"
private val SAFE_CONTEXT_KEYS = setOf(
    "apkReason",
    "apkVerificationReason",
    "biometricErrorCode",
    "cancelled",
    "cellularApprovalRequired",
    "downgradeConfirmationRequired",
    "googleStatusCode",
    "httpStatus",
    "knownSizeBytes",
    "operation",
    "packageName",
    "packageOperationCancelled",
    "reauthorizationRequired",
    "verificationReason",
)
