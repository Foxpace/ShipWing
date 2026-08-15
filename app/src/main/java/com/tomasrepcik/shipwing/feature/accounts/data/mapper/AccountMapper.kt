package com.tomasrepcik.shipwing.feature.accounts.data.mapper

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import java.time.Instant

fun AccountEntity.toDomain() = AccountProfile(
    id = AccountId(id),
    label = label,
    type = AccountType.valueOf(type),
    email = email,
    isConnected = isConnected,
    lastSyncedAt = lastSyncedAtEpochMillis?.let(Instant::ofEpochMilli),
)
