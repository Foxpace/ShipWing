package com.tomasrepcik.shipwing.feature.accounts.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY label COLLATE NOCASE")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun account(id: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE type = :type AND email = :email COLLATE NOCASE LIMIT 1")
    suspend fun accountByIdentity(type: String, email: String): AccountEntity?

    @Query("SELECT * FROM accounts ORDER BY label COLLATE NOCASE")
    suspend fun all(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: AccountEntity)

    @Transaction
    suspend fun reconnect(accountToWrite: AccountEntity): AccountEntity {
        val localExistingAccount = accountByIdentity(accountToWrite.type, accountToWrite.email)
        val mergedAccountToWrite = accountToWrite.copy(
            id = localExistingAccount?.id ?: accountToWrite.id,
            label = localExistingAccount?.label ?: accountToWrite.label,
            lastRefreshedAtEpochMillis = localExistingAccount?.lastRefreshedAtEpochMillis,
        )
        upsert(mergedAccountToWrite)
        return mergedAccountToWrite
    }

    @Query("UPDATE accounts SET label = :label WHERE id = :id")
    suspend fun updateLabel(id: String, label: String)

    @Query("UPDATE accounts SET isConnected = 0 WHERE id = :id")
    suspend fun disconnect(id: String)

    @Query("UPDATE accounts SET lastRefreshedAtEpochMillis = :refreshedAt WHERE id = :id")
    suspend fun markRefreshed(id: String, refreshedAt: Long)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()
}
