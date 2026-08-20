package com.tomasrepcik.shipwing.feature.applications.presentation

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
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
    fun `Given combined application filters when visible applications are read then only matching identity remains`() {
        // GIVEN
        val state = ApplicationsUiState(
            applications = applications,
            query = "com.example.alpha",
            favoritesOnly = true,
            accountFilter = ACCOUNT_A,
            installedFilter = InstalledFilter.INSTALLED,
            newBuildsOnly = true,
        )

        // WHEN
        val visible = state.visibleApplications

        // THEN
        assertEquals(listOf(ALPHA), visible)
    }

    @Test
    fun `Given applications with mixed update states when sorted by update then availability precedes name`() {
        // GIVEN
        val state = ApplicationsUiState(
            applications = applications.reversed(),
            sort = ApplicationSort.UPDATE,
        )

        // WHEN
        val visible = state.visibleApplications

        // THEN
        assertEquals(listOf(ALPHA, CHARLIE, BETA), visible)
    }

    @Test
    fun `Given application group modes when labels are requested then each mode returns its domain label`() {
        // GIVEN
        val accountState = state(ApplicationGroup.ACCOUNT)
        val installedState = state(ApplicationGroup.INSTALLED)
        val updateState = state(ApplicationGroup.UPDATE)
        val recentState = state(ApplicationGroup.RECENT)

        // WHEN
        val labels = listOf(
            accountState.groupKey(ALPHA),
            installedState.groupKey(ALPHA),
            installedState.groupKey(CHARLIE),
            updateState.groupKey(ALPHA),
            recentState.groupKey(ALPHA),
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
        val ALPHA = TestFixtures.application(
            identity = AppIdentity(ACCOUNT_A, "com.example.alpha"),
            installedVersionCode = 10,
            latestVersionCode = 11,
        ).copy(
            name = "Alpha",
            accountLabel = "Team A",
            isFavorite = true,
            lastUpdatedAt = Instant.parse("2026-08-10T12:00:00Z"),
        )
        val BETA = TestFixtures.application(
            identity = AppIdentity(ACCOUNT_B, "com.example.beta"),
            installedVersionCode = 20,
            latestVersionCode = 20,
        ).copy(
            name = "Beta",
            accountLabel = "Team B",
            lastUpdatedAt = Instant.parse("2026-08-09T12:00:00Z"),
        )
        val CHARLIE = TestFixtures.application(
            identity = AppIdentity(ACCOUNT_A, "com.example.charlie"),
            installedVersionCode = null,
            latestVersionCode = 1,
        ).copy(
            name = "Charlie",
            accountLabel = "Team A",
            isFavorite = true,
            lastUpdatedAt = null,
        )
        val applications = listOf(BETA, CHARLIE, ALPHA)
    }
}
