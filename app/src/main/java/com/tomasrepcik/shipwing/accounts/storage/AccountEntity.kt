package com.tomasrepcik.shipwing.accounts.storage

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.accounts.AccountType
import java.time.Instant

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val label: String,
    val type: String,
    val email: String,
    val encryptedCredential: String,
    val isConnected: Boolean,
    val lastRefreshedAtEpochMillis: Long?,
)

fun AccountEntity.toDomain() = Account(
    id = AccountId(id),
    label = label,
    type = AccountType.valueOf(type),
    email = email,
    isConnected = isConnected,
    lastRefreshedAt = lastRefreshedAtEpochMillis?.let(Instant::ofEpochMilli),
)
