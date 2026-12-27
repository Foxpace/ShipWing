package com.tomasrepcik.shipwing.testing

import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.security.StoredApkFileId
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey
import com.tomasrepcik.shipwing.platform.security.StoredApkFileMetadata
import com.tomasrepcik.shipwing.platform.security.StoredApkFileStore
import org.junit.Assert.assertTrue

internal const val FIXTURE_PACKAGE = "com.example.shipwing.installfixture"

internal const val FIXTURE_NAME = "ShipWing install test"
internal const val FIXTURE_ACCOUNT = "QA team"

internal enum class FixtureBuild(val code: Long, val asset: String) {
    FIRST(1, "install-fixture.apk"),
    UPDATE(2, "update-fixture.apk");

    suspend fun storeIn(files: StoredApkFileStore, accountId: String): StoredApkFileKey {
        val metadata = StoredApkFileMetadata(accountId, FIXTURE_PACKAGE, code, "")
        val key = StoredApkFileKey(StoredApkFileId.create(), metadata)
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        assets.open(asset).use { input ->
            assertTrue(files.write(key, input) {} is AppResult.Success)
        }
        return key
    }
}
