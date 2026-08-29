package com.tomasrepcik.shipwing.accounts.manage

import com.tomasrepcik.shipwing.accounts.Account
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.AccountType
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountEmailIconLabelsTest {
    @Test
    fun `Given distinct first email letters when labels are created then each icon uses one letter`() {
        // GIVEN
        val accounts = listOf(
            account("qa", "qa@example.com"),
            account("developer", "developer@example.com"),
        )

        // WHEN
        val labels = createAccountEmailIconLabels(accounts)

        // THEN
        assertEquals("Q", labels.getValue(AccountId("qa")))
        assertEquals("D", labels.getValue(AccountId("developer")))
    }

    @Test
    fun `Given matching first email letters when labels are created then letters are added until unique`() {
        // GIVEN
        val accounts = listOf(
            account("alice", "alice@example.com"),
            account("amy", "amy@example.com"),
        )

        // WHEN
        val labels = createAccountEmailIconLabels(accounts)

        // THEN
        assertEquals("AL", labels.getValue(AccountId("alice")))
        assertEquals("AM", labels.getValue(AccountId("amy")))
    }

    @Test
    fun `Given the same email for both account types when labels are created then provider letters distinguish them`() {
        // GIVEN
        val accounts = listOf(
            account("google", "qa@example.com", AccountType.GOOGLE),
            account("service", "qa@example.com", AccountType.SERVICE_ACCOUNT),
        )

        // WHEN
        val labels = createAccountEmailIconLabels(accounts)

        // THEN
        assertEquals("QG", labels.getValue(AccountId("google")))
        assertEquals("QS", labels.getValue(AccountId("service")))
    }

    private fun account(
        id: String,
        email: String,
        type: AccountType = AccountType.GOOGLE,
    ) = Account(
        id = AccountId(id),
        label = email,
        type = type,
        email = email,
        isConnected = true,
        lastRefreshedAt = null,
    )
}
