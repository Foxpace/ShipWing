package com.tomasrepcik.shipwing.feature.accounts.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val label: String,
    val type: String,
    val email: String,
    val credentialEnvelope: String,
    val isConnected: Boolean,
    val lastSyncedAtEpochMillis: Long?,
)
