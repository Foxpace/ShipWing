package com.tomasrepcik.shipwing.platform

object AppDiagnostics {
    private val pendingIssues = ArrayDeque<DiagnosticIssue>()
    private var recorder: ((DiagnosticIssue) -> Unit)? = null

    internal fun record(issue: DiagnosticIssue) {
        synchronized(pendingIssues) {
            val active = recorder
            if (active == null) {
                if (pendingIssues.size == MAX_RECENT_ISSUES) pendingIssues.removeFirst()
                pendingIssues.addLast(issue)
            } else active(issue)
        }
    }

    fun connectRecorder(record: ((DiagnosticIssue) -> Unit)?) {
        synchronized(pendingIssues) {
            recorder = record
            if (record != null) {
                while (pendingIssues.isNotEmpty()) record(pendingIssues.removeFirst())
            }
        }
    }

    fun recentIssues(): List<DiagnosticIssue> = synchronized(pendingIssues) {
        pendingIssues.toList()
    }

    fun clearRecentIssues() {
        synchronized(pendingIssues) { pendingIssues.clear() }
    }

    private const val MAX_RECENT_ISSUES = 100
}
