package com.tomasrepcik.shipwing.feature.history.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "installation_history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: String,
    val packageName: String,
    val applicationName: String,
    val track: String,
    val releaseName: String,
    val versionCode: Long,
    val timestampEpochMillis: Long,
    val action: String,
    val result: String,
    val errorCode: String?,
    val safeDiagnostic: String?,
)
