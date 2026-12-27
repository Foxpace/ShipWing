package com.tomasrepcik.shipwing.accounts

import androidx.room.withTransaction
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetCleanup
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey
import com.tomasrepcik.shipwing.platform.then
import kotlinx.coroutines.withContext

internal class LocalAccountDataRemover(
    private val localDatabase: ShipWingDatabase,
    private val downloads: DownloadedApkSetCleanup,
    private val dispatchers: DispatchersProvider,
) : AccountDataRemover {
    override suspend fun removeAccountData(accountId: AccountId): AppResult<Unit> = withContext(dispatchers.io) {
        val removed = runSuspendAsAppResult(::mapAccountRemovalError) {
            localDatabase.withTransaction { removeRoomData(accountId.value) }
        }.then { it }
        downloads.completeApkFileCleanup(removed, "removeAccountApkFile")
    }

    private suspend fun removeRoomData(accountId: String): AppResult<List<StoredApkFileKey>> {
        val files = downloads.filesForAccount(accountId)
        if (files is AppResult.Failure) return files

        localDatabase.downloadedApkSetDao().deleteForAccount(accountId)
        localDatabase.installationAttemptDao().deleteForAccount(accountId)
        localDatabase.settingsDao().deleteForAccount(accountId)
        localDatabase.buildNotificationDeliveryDao().deleteForAccount(accountId)
        localDatabase.accountDao().delete(accountId)
        return files
    }

    private fun mapAccountRemovalError(cause: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Atomic local account removal failed",
        cause = cause,
    )
}
