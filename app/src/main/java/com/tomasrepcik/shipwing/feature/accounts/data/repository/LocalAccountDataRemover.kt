package com.tomasrepcik.shipwing.feature.accounts.data.repository

import androidx.room.withTransaction
import com.tomasrepcik.shipwing.core.common.AppDiagnostics
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.database.ShipWingDatabase
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.security.StoredApkFileStore
import com.tomasrepcik.shipwing.core.security.model.StoredApkFileKey
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountDataRemover
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.feature.downloads.data.local.storedApkFileKeys
import kotlinx.coroutines.withContext

internal class LocalAccountDataRemover(
    private val localDatabase: ShipWingDatabase,
    private val localApkFiles: StoredApkFileStore,
    private val dispatchers: DispatchersProvider,
) : AccountDataRemover {
    override suspend fun removeAccountData(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        when (val localRemovalResult = removeRoomData(accountId)) {
            is AppResult.Failure -> localRemovalResult
            is AppResult.Success -> {
                removeApkFiles(localRemovalResult.value)
                AppResult.Success(Unit)
            }
        }
    }

    private suspend fun removeRoomData(accountId: AccountId): AppResult<List<StoredApkFileKey>> {
        val localApkFileKeysResult = loadLocalApkFileKeys(accountId)
        if (localApkFileKeysResult is AppResult.Failure) return localApkFileKeysResult

        val localApkFileKeys = (localApkFileKeysResult as AppResult.Success).value
        val localRemovalResult = runSuspendAsAppResult(::mapAccountRemovalError) {
            localDatabase.withTransaction {
                localDatabase.downloadedApkSetDao().deleteForAccount(accountId.value)
                localDatabase.installationAttemptDao().deleteForAccount(accountId.value)
                localDatabase.settingsDao().deleteForAccount(accountId.value)
                localDatabase.publishedBuildNotificationDao().deleteForAccount(accountId.value)
                localDatabase.accountDao().delete(accountId.value)
            }
        }

        return when (localRemovalResult) {
            is AppResult.Failure -> localRemovalResult
            is AppResult.Success -> AppResult.Success(localApkFileKeys)
        }
    }

    private suspend fun loadLocalApkFileKeys(accountId: AccountId): AppResult<List<StoredApkFileKey>> {
        val localDownloadsResult = runSuspendAsAppResult(::mapAccountRemovalError) {
            localDatabase.downloadedApkSetDao().forAccount(accountId.value)
        }
        if (localDownloadsResult is AppResult.Failure) return localDownloadsResult

        val localDownloadedApkSets = (localDownloadsResult as AppResult.Success).value

        return storedApkFileKeys(localDownloadedApkSets)
    }

    private fun storedApkFileKeys(downloadedApkSets: List<DownloadedApkSetEntity>): AppResult<List<StoredApkFileKey>> {
        val storedApkFileKeys = mutableListOf<StoredApkFileKey>()
        downloadedApkSets.forEach { localDownloadedApkSet ->
            when (val storedApkFileKeysResult = localDownloadedApkSet.storedApkFileKeys()) {
                is AppResult.Success -> storedApkFileKeys += storedApkFileKeysResult.value
                is AppResult.Failure -> return storedApkFileKeysResult
            }
        }

        return AppResult.Success(storedApkFileKeys)
    }

    private fun removeApkFiles(keys: List<StoredApkFileKey>) {
        keys.forEach { key ->
            val localApkFileDeletionResult = localApkFiles.delete(key)

            if (localApkFileDeletionResult is AppResult.Failure) {
                AppDiagnostics.recordError(localApkFileDeletionResult.error, operation = "removeAccountApkFile")
            }
        }
    }

    private fun mapAccountRemovalError(cause: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Atomic local account removal failed",
        cause = cause,
    )
}
