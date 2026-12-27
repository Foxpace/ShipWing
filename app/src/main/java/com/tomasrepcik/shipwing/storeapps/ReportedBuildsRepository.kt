package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.platform.AppResult

interface ReportedBuildsRepository {
    suspend fun versionCodes(id: StoreAppPackageId): AppResult<Set<Long>>
    suspend fun hasGeneratedApks(id: StoreAppPackageId, versionCode: Long): AppResult<Boolean>
}
