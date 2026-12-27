package com.tomasrepcik.shipwing.diagnostics

import com.tomasrepcik.shipwing.platform.AppResult
import kotlinx.coroutines.flow.Flow

interface DiagnosticRepository {
    fun observeIssues(): Flow<AppResult<List<SavedDiagnosticIssue>>>
}
