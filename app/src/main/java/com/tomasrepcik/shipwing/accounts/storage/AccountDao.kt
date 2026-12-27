package com.tomasrepcik.shipwing.accounts.storage

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY label COLLATE NOCASE")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT label FROM accounts WHERE id = :id")
    fun observeLabel(id: String): Flow<String?>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun account(id: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE type = :type AND email = :email COLLATE NOCASE LIMIT 1")
    suspend fun accountByIdentity(type: String, email: String): AccountEntity?

    @Query("SELECT * FROM accounts ORDER BY label COLLATE NOCASE")
    suspend fun all(): List<AccountEntity>

    @Upsert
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

    @Query("UPDATE accounts SET encryptedCredential = :replacement WHERE id = :id AND encryptedCredential = :previous")
    suspend fun replaceCredential(id: String, previous: String, replacement: String)

    @Query("UPDATE accounts SET lastRefreshedAtEpochMillis = :refreshedAt WHERE id = :id")
    suspend fun markRefreshed(id: String, refreshedAt: Long)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun delete(id: String)
}
