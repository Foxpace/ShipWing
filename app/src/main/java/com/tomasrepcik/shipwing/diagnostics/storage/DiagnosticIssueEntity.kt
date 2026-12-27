package com.tomasrepcik.shipwing.diagnostics.storage

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tomasrepcik.shipwing.diagnostics.SavedDiagnosticIssue
import com.tomasrepcik.shipwing.platform.DiagnosticIssue
import kotlinx.serialization.json.Json

@Entity(tableName = "diagnostic_issues")
data class DiagnosticIssueEntity(
    @PrimaryKey val id: String,
    val recordedAt: Long,
    val issueJson: String,
) {
    fun toSavedIssue() = SavedDiagnosticIssue(id, recordedAt, Json.decodeFromString<DiagnosticIssue>(issueJson))
}

fun SavedDiagnosticIssue.toEntity() = DiagnosticIssueEntity(id, recordedAt, Json.encodeToString(issue))
