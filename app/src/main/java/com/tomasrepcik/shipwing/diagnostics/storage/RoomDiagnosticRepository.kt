package com.tomasrepcik.shipwing.diagnostics.storage

import com.tomasrepcik.shipwing.diagnostics.DiagnosticRepository
import com.tomasrepcik.shipwing.diagnostics.SavedDiagnosticIssue
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.asAppResult
import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomDiagnosticRepository(
    private val localIssues: DiagnosticIssueDao,
    private val clock: Clock,
) : DiagnosticRepository {
    override fun observeIssues(): Flow<AppResult<List<SavedDiagnosticIssue>>> = localIssues.observeIssues()
        .map { localEntities ->
            val cutoff = clock.millis() - DIAGNOSTIC_RETENTION_MILLIS
            localEntities.filter { it.recordedAt > cutoff }.map(DiagnosticIssueEntity::toSavedIssue)
        }
        .asAppResult(AppError(AppErrorCode.STORAGE, "Local diagnostics could not be loaded"))
}

internal val DIAGNOSTIC_RETENTION_MILLIS = Duration.ofDays(30).toMillis()
