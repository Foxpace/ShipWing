package com.tomasrepcik.shipwing.feature.accounts.data.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import com.tomasrepcik.shipwing.feature.accounts.data.local.toDomain
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class EncryptedAccountRepository(
    private val dao: AccountDao,
    private val credentials: EncryptedCredentialStore,
    private val dispatchers: DispatchersProvider,
) : AccountRepository {
    override fun observeAccounts(): Flow<AppResult<List<AccountProfile>>> = dao.observeAll()
        .map<List<AccountEntity>, AppResult<List<AccountProfile>>> { accounts ->
            AppResult.Success(accounts.map(AccountEntity::toDomain))
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(AppResult.Failure(accountStorageError(throwable)))
        }

    override suspend fun accounts(): AppResult<List<AccountProfile>> = withContext(dispatchers.io) {
        suspendAppResultOf(::accountStorageError) { dao.all().map(AccountEntity::toDomain) }
    }

    override suspend fun importServiceAccount(json: String): AppResult<AccountId> = withContext(dispatchers.io) {
        val credential = credentials.decodeServiceAccount(json)
        when (credential) {
            is AppResult.Success -> credentials.persist(AccountType.SERVICE_ACCOUNT, credential.value)
            is AppResult.Failure -> credential
        }
    }

    override suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId> =
        withContext(dispatchers.io) {
            when (val credential = credentials.googleCredential(email, accessToken)) {
                is AppResult.Success -> credentials.persist(AccountType.GOOGLE, credential.value)
                is AppResult.Failure -> credential
            }
        }

    override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> =
        withContext(dispatchers.io) {
            when (val entity = suspendAppResultOf(::accountStorageError) { dao.account(accountId.value) }) {
                is AppResult.Success -> credentials.decrypt(entity.value, accountId)
                is AppResult.Failure -> entity
            }
        }

    override suspend fun updateLabel(accountId: AccountId, label: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            if (label.isBlank()) {
                AppResult.Failure(
                    com.tomasrepcik.shipwing.core.common.AppError(
                        com.tomasrepcik.shipwing.core.common.AppErrorCode.VALIDATION,
                        "Account label is blank",
                    ),
                )
            } else {
                suspendAppResultOf(::accountStorageError) { dao.updateLabel(accountId.value, label.trim()) }
            }
        }

    override suspend fun disconnect(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::accountStorageError) { dao.disconnect(accountId.value) }
    }

    override suspend fun markSynced(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::accountStorageError) {
            dao.markSynced(accountId.value, System.currentTimeMillis())
        }
    }

    override suspend fun remove(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::accountStorageError) { dao.delete(accountId.value) }
    }
}
