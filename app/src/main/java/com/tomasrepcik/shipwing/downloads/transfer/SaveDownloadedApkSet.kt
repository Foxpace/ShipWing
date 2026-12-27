package com.tomasrepcik.shipwing.downloads.transfer

import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetCleanup
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetEntityFactory
import com.tomasrepcik.shipwing.downloads.storage.mapDownloadStorageError
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild

internal class SaveDownloadedApkSet(
    private val cleanup: DownloadedApkSetCleanup,
    private val factory: DownloadedApkSetEntityFactory,
    private val persist: suspend (DownloadedApkSetEntity) -> Unit,
) {
    suspend operator fun invoke(id: String, build: StoreAppBuild, files: DownloadedApkFiles): AppResult<Unit> {
        var write: AppResult<Unit>? = null
        try {
            write = save(id, build, files)
        } finally {
            if (write !is AppResult.Success) {
                cleanup.discardApkFiles(files.keys).recordFailure("discardUnstoredApkFiles")
            }
        }
        return write
    }

    private suspend fun save(id: String, build: StoreAppBuild, files: DownloadedApkFiles) =
        runSuspendAsAppResult(::mapDownloadStorageError) {
            persist(factory.create(id, build, files.keys, files.plaintextBytes))
        }
}
