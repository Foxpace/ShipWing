package com.tomasrepcik.shipwing.diagnostics.storage

import com.tomasrepcik.shipwing.testing.TestClock
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.toDiagnosticIssue
import kotlinx.coroutines.flow.MutableStateFlow

internal class DiagnosticStorageFixture(failedWrites: Int = 0) {
    val clock = TestClock()
    val dao = FakeDiagnosticIssueDao(failedWrites)
    val issue = AppError(
        AppErrorCode.UNAUTHORIZED,
        "secret raw text",
        context = mapOf("httpStatus" to "401", "accessToken" to "secret-token"),
    ).toDiagnosticIssue("refreshAccount")

    class FakeDiagnosticIssueDao(private var failedWrites: Int) : DiagnosticIssueDao {
        val rows = MutableStateFlow<List<DiagnosticIssueEntity>>(emptyList())
        override fun observeIssues() = rows
        override suspend fun insert(issue: DiagnosticIssueEntity) {
            if (failedWrites > 0) {
                failedWrites--
                error("private database exception")
            }
            rows.value = (rows.value.filterNot { it.id == issue.id } + issue).sortedByDescending { it.recordedAt }
        }
        override suspend fun deleteExpired(cutoff: Long) {
            rows.value = rows.value.filter { it.recordedAt > cutoff }
        }
    }
}
