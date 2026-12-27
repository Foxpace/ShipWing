package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.diagnostics.SavedDiagnosticIssue
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.toDiagnosticIssue

internal object DiagnosticFixtures {
    fun storageError() = AppError(AppErrorCode.STORAGE, "database unavailable")

    fun authorizationError() = AppError(
        AppErrorCode.UNAUTHORIZED, "private text", context = mapOf("httpStatus" to "401"),
    )

    fun accessDenied(): SavedDiagnosticIssue {
        val error = AppError(AppErrorCode.FORBIDDEN, "private", context = mapOf("httpStatus" to "403"))
        return SavedDiagnosticIssue("first", 1_788_681_038_000L, error.toDiagnosticIssue("metadata refresh"))
    }
}
