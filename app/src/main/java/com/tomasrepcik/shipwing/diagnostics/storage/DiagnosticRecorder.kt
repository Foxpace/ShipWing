package com.tomasrepcik.shipwing.diagnostics.storage

import com.tomasrepcik.shipwing.platform.AppLogger as l
import com.tomasrepcik.shipwing.diagnostics.SavedDiagnosticIssue
import com.tomasrepcik.shipwing.platform.DiagnosticIssue
import java.time.Clock
import java.util.UUID
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class DiagnosticRecorder(
    private val localIssues: DiagnosticIssueDao,
    private val clock: Clock,
    private val applicationScope: CoroutineScope,
) {
    // One consumer owns writes and cleanup; no detached write jobs can outlive the app scope.
    private val pendingIssues = Channel<SavedDiagnosticIssue>(Channel.UNLIMITED)
    private var recordingJob: Job? = null
    @Volatile private var acceptingIssues = false

    fun record(issue: DiagnosticIssue) {
        if (!acceptingIssues) return
        pendingIssues.trySend(SavedDiagnosticIssue(UUID.randomUUID().toString(), clock.millis(), issue))
    }

    fun start() {
        if (recordingJob?.isActive == true) return
        acceptingIssues = true
        recordingJob = applicationScope.launch {
            pruneExpired()
            while (currentCoroutineContext().isActive) {
                val issue = withTimeoutOrNull(CLEANUP_INTERVAL_MILLIS) { pendingIssues.receive() }
                if (issue == null) pruneExpired() else saveIssue(issue)
            }
        }
    }

    suspend fun stop() {
        acceptingIssues = false
        recordingJob?.cancelAndJoin()
        recordingJob = null
        discardPendingIssues()
    }

    private fun discardPendingIssues() {
        var pendingIssue = pendingIssues.tryReceive().getOrNull()
        while (pendingIssue != null) {
            pendingIssue = pendingIssues.tryReceive().getOrNull()
        }
    }

    private suspend fun saveIssue(issue: SavedDiagnosticIssue) = writeSafely {
        localIssues.saveAndPrune(issue.toEntity(), clock.millis() - DIAGNOSTIC_RETENTION_MILLIS)
    }

    private suspend fun pruneExpired() = writeSafely {
        localIssues.deleteExpired(clock.millis() - DIAGNOSTIC_RETENTION_MILLIS)
    }

    private suspend fun writeSafely(write: suspend () -> Unit) {
        val error = AppError(AppErrorCode.STORAGE, "Local diagnostic storage unavailable")
        val result = runSuspendAsAppResult(error, write)
        // Sending this failure to the recorder would try to write to the same storage again.
        if (result is AppResult.Failure) {
            l.w("Could not write to local diagnostic storage.", result.error)
        }
    }

    private companion object {
        const val CLEANUP_INTERVAL_MILLIS = 60_000L
    }
}
