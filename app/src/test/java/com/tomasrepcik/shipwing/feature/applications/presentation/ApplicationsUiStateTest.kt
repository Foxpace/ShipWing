package com.tomasrepcik.shipwing.feature.applications.presentation

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationGroup
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationGroupKey
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationSort
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsUiState
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.InstalledFilter
import com.tomasrepcik.shipwing.test.TestFixtures
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class ApplicationsUiStateTest {
    @Test
    fun `Given combined store app filters when visible apps are read then only the matching package remains`() {
        // GIVEN
        val applicationsState = ApplicationsUiState(
            applications = applications,
            query = "com.example.alpha",
            favoritesOnly = true,
            accountFilter = ACCOUNT_A,
            installedFilter = InstalledFilter.INSTALLED,
            newBuildsOnly = true,
        )

        // WHEN
        val visibleApplications = applicationsState.visibleApplications

        // THEN
        assertEquals(listOf(ALPHA), visibleApplications)
    }

    @Test
    fun `Given applications with mixed update states when sorted by update then availability precedes name`() {
        // GIVEN
        val applicationsState = ApplicationsUiState(
            applications = applications.reversed(),
            sort = ApplicationSort.UPDATE,
        )

        // WHEN
        val visibleApplications = applicationsState.visibleApplications

        // THEN
        assertEquals(listOf(ALPHA, CHARLIE, BETA), visibleApplications)
    }

    @Test
    fun `Given store app group modes when labels are requested then each mode returns its domain label`() {
        // GIVEN
        val accountState = state(ApplicationGroup.ACCOUNT)
        val installedState = state(ApplicationGroup.INSTALLED)
        val updateState = state(ApplicationGroup.UPDATE)
        val recentState = state(ApplicationGroup.RECENT)

        // WHEN
        val labels = listOf(
            accountState.calculateGroupKey(ALPHA),
            installedState.calculateGroupKey(ALPHA),
            installedState.calculateGroupKey(CHARLIE),
            updateState.calculateGroupKey(ALPHA),
            recentState.calculateGroupKey(ALPHA),
        )

        // THEN
        assertEquals(
            listOf(
                ApplicationGroupKey.Dynamic("Team A"),
                ApplicationGroupKey.Installed,
                ApplicationGroupKey.NotInstalled,
                ApplicationGroupKey.UpdateAvailable,
                ApplicationGroupKey.Dynamic("2026-08-10"),
            ),
            labels,
        )
    }

    private fun state(group: ApplicationGroup) = ApplicationsUiState(group = group)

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
