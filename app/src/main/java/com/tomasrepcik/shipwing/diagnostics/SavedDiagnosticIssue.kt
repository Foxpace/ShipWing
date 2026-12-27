package com.tomasrepcik.shipwing.diagnostics

import com.tomasrepcik.shipwing.platform.DiagnosticIssue

// Only a redacted snapshot crosses into diagnostic storage.
data class SavedDiagnosticIssue(
    val id: String,
    val recordedAt: Long,
    val issue: DiagnosticIssue,
)
