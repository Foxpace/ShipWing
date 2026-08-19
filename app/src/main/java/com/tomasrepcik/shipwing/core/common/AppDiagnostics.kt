package com.tomasrepcik.shipwing.core.common

import java.util.logging.Level
import java.util.logging.Logger

object AppDiagnostics {
    private val logger = Logger.getLogger(LOG_TAG)

    fun error(error: AppError, operation: String? = null) {
        logger.log(Level.SEVERE, message(error, operation))
    }

    fun message(error: AppError, operation: String? = null): String = buildString {
        append(ERROR_PREFIX)
        operation?.let { value -> append(" operation=").append(value) }
        append(" code=").append(error.code.name)
        append(" retryable=").append(error.isRetryable)
        append(" diagnostic=\"").append(error.diagnosticMessage).append('"')
        error.cause?.let { cause -> append(" cause=").append(cause.javaClass.simpleName) }
        val safeContext = error.context.filterKeys(SAFE_CONTEXT_KEYS::contains)
        if (safeContext.isNotEmpty()) append(" context=").append(safeContext)
    }

    private const val LOG_TAG = "ShipWing"
    private const val ERROR_PREFIX = "[SHIPWING_ERROR]"
    private val SAFE_CONTEXT_KEYS = setOf(
        "artifactReason",
        "biometricErrorCode",
        "cancelled",
        "cellularApprovalRequired",
        "downgradeConfirmationRequired",
        "googleStatusCode",
        "httpStatus",
        "knownSizeBytes",
        "operation",
        "packageName",
        "reauthorizationRequired",
        "verificationReason",
    )
}
