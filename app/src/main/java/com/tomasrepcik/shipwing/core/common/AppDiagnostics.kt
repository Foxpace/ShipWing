package com.tomasrepcik.shipwing.core.common

import java.util.logging.Level
import java.util.logging.Logger

object AppDiagnostics {
    private val logger = Logger.getLogger(LOG_TAG)
    private val recentIssues = ArrayDeque<DiagnosticIssue>()

    fun recordError(error: AppError, operation: String? = null) {
        val issue = error.toDiagnosticIssue(operation)
        synchronized(recentIssues) {
            if (recentIssues.size == MAX_RECENT_ISSUES) recentIssues.removeFirst()
            recentIssues.addLast(issue)
        }
        logger.log(Level.SEVERE, issue.message())
    }

    fun recentIssues(): List<DiagnosticIssue> = synchronized(recentIssues) {
        recentIssues.toList()
    }

    fun clearRecentIssues() {
        synchronized(recentIssues) { recentIssues.clear() }
    }

    fun message(error: AppError, operation: String? = null): String =
        error.toDiagnosticIssue(operation).message()

    private const val LOG_TAG = "ShipWing"
    private const val MAX_RECENT_ISSUES = 100
}
