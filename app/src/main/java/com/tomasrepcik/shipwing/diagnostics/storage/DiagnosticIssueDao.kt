package com.tomasrepcik.shipwing.diagnostics.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DiagnosticIssueDao {
    @Query("SELECT * FROM diagnostic_issues ORDER BY recordedAt DESC, id DESC")
    fun observeIssues(): Flow<List<DiagnosticIssueEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(issue: DiagnosticIssueEntity)

    @Query("DELETE FROM diagnostic_issues WHERE recordedAt <= :cutoff")
    suspend fun deleteExpired(cutoff: Long)

    @Transaction
    suspend fun saveAndPrune(issue: DiagnosticIssueEntity, cutoff: Long) {
        insert(issue)
        deleteExpired(cutoff)
    }
}
