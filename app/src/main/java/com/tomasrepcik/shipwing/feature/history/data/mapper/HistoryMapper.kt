package com.tomasrepcik.shipwing.feature.history.data.mapper

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.InstallAction
import com.tomasrepcik.shipwing.core.model.InstallResult
import com.tomasrepcik.shipwing.core.model.InstallationHistory
import com.tomasrepcik.shipwing.feature.history.data.local.HistoryEntity
import java.time.Instant

fun HistoryEntity.toDomain() = InstallationHistory(
    id = id,
    identity = AppIdentity(AccountId(accountId), packageName),
    applicationName = applicationName,
    track = track,
    releaseName = releaseName,
    versionCode = versionCode,
    timestamp = Instant.ofEpochMilli(timestampEpochMillis),
    action = InstallAction.valueOf(action),
    result = InstallResult.valueOf(result),
    errorCode = errorCode,
    safeDiagnostic = safeDiagnostic,
)
