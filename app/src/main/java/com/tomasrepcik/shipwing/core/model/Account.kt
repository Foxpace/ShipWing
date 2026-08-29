package com.tomasrepcik.shipwing.core.model

import java.time.Instant

@JvmInline
value class AccountId(val value: String)

enum class AccountType { GOOGLE, SERVICE_ACCOUNT }

data class Account(
    val id: AccountId,
    val label: String,
    val type: AccountType,
    val email: String,
    val isConnected: Boolean,
    val lastRefreshedAt: Instant?,
)
