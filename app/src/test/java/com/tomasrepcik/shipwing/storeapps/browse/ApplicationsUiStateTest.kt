package com.tomasrepcik.shipwing.storeapps.browse

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.testing.TestFixtures
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class ApplicationsUiStateTest {
    @Test
    fun `Given a package query when visible apps are read then only the matching app remains`() {
        // GIVEN
        val state = ApplicationsUiState(applications = applications, query = "com.example.alpha")
        // WHEN
        val visible = state.visibleApplications
        // THEN
        assertEquals(listOf(ALPHA), visible)
    }

    @Test
    fun `Given apps from two accounts when overview groups are read then each account has alphabetical apps`() {
        // GIVEN
        val state = ApplicationsUiState(applications = applications)
        // WHEN
        val groups = state.accountGroups
        // THEN
        assertEquals(listOf("Team A", "Team B"), groups.map { it.label })
        assertEquals(listOf(ALPHA, CHARLIE), groups.first().apps)
        assertEquals(listOf(BETA), groups.last().apps)
    }

    @Test
    fun `Given two apps named Alpha in one account when browsing then their packages distinguish them`() {
        // GIVEN
        val other = CHARLIE.copy(displayName = "Alpha")
        val state = ApplicationsUiState(applications = listOf(ALPHA, other))

        // WHEN
        val rows = state.visibleApplications.map(state::cardFor)

        // THEN
        assertEquals(listOf(true, true), rows.map { it.showPackageName })
    }

    @Test
    fun `Given the same app name across accounts when browsing then account headings distinguish them`() {
        // GIVEN
        val other = BETA.copy(displayName = "Alpha")
        val state = ApplicationsUiState(applications = listOf(ALPHA, other))

        // WHEN
        val rows = state.visibleApplications.map(state::cardFor)

        // THEN
        assertEquals(listOf(false, false), rows.map { it.showPackageName })
    }

    private companion object {
        val ACCOUNT_A = AccountId("a")
        val ACCOUNT_B = AccountId("b")
        val ALPHA = TestFixtures.storeAppPackage(
            storeAppPackageId = StoreAppPackageId(ACCOUNT_A, "com.example.alpha"),
            installedVersionCode = 10,
            latestVersionCode = 11,
        ).copy(
            displayName = "Alpha",
            accountLabel = "Team A",
            isFavorite = true,
            lastUpdatedAt = Instant.parse("2026-08-10T12:00:00Z"),
        )
        val BETA = TestFixtures.storeAppPackage(
            storeAppPackageId = StoreAppPackageId(ACCOUNT_B, "com.example.beta"),
            installedVersionCode = 20,
            latestVersionCode = 20,
        ).copy(
            displayName = "Beta",
            accountLabel = "Team B",
            lastUpdatedAt = Instant.parse("2026-08-09T12:00:00Z"),
        )
        val CHARLIE = TestFixtures.storeAppPackage(
            storeAppPackageId = StoreAppPackageId(ACCOUNT_A, "com.example.charlie"),
            installedVersionCode = null,
            latestVersionCode = 1,
        ).copy(
            displayName = "Charlie",
            accountLabel = "Team A",
            isFavorite = true,
            lastUpdatedAt = null,
        )
        val applications = listOf(BETA, CHARLIE, ALPHA)
    }
}
