package com.tomasrepcik.shipwing.feature.applications.presentation

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationGroup
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationSort
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsUiState
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.InstalledFilter
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class ApplicationsUiStateTest {
    @Test
    fun filtersAcrossIdentityFavoritesInstalledAndUpdates() {
        val state = ApplicationsUiState(
            applications = applications,
            query = "com.example.alpha",
            favoritesOnly = true,
            accountFilter = ACCOUNT_A,
            installedFilter = InstalledFilter.INSTALLED,
            newBuildsOnly = true,
        )

        assertEquals(listOf(ALPHA), state.visibleApplications)
    }

    @Test
    fun sortsByUpdateAvailabilityThenName() {
        val state = ApplicationsUiState(
            applications = applications.reversed(),
            sort = ApplicationSort.UPDATE,
        )

        assertEquals(listOf(ALPHA, CHARLIE, BETA), state.visibleApplications)
    }

    @Test
    fun groupsByAccountInstalledUpdateAndRecentDate() {
        assertEquals("Team A", state(ApplicationGroup.ACCOUNT).groupLabel(ALPHA))
        assertEquals("Installed", state(ApplicationGroup.INSTALLED).groupLabel(ALPHA))
        assertEquals("Not installed", state(ApplicationGroup.INSTALLED).groupLabel(CHARLIE))
        assertEquals("Update available", state(ApplicationGroup.UPDATE).groupLabel(ALPHA))
        assertEquals("2026-08-10", state(ApplicationGroup.RECENT).groupLabel(ALPHA))
    }

    private fun state(group: ApplicationGroup) = ApplicationsUiState(group = group)

    private companion object {
        val ACCOUNT_A = AccountId("a")
        val ACCOUNT_B = AccountId("b")
        val ALPHA = application(
            account = ACCOUNT_A,
            packageName = "com.example.alpha",
            name = "Alpha",
            favorite = true,
            installed = 10,
            latest = 11,
            updated = "2026-08-10T12:00:00Z",
        )
        val BETA = application(
            account = ACCOUNT_B,
            packageName = "com.example.beta",
            name = "Beta",
            favorite = false,
            installed = 20,
            latest = 20,
            updated = "2026-08-09T12:00:00Z",
        )
        val CHARLIE = application(
            account = ACCOUNT_A,
            packageName = "com.example.charlie",
            name = "Charlie",
            favorite = true,
            installed = null,
            latest = 1,
            updated = null,
        )
        val applications = listOf(BETA, CHARLIE, ALPHA)

        @Suppress("LongParameterList")
        fun application(
            account: AccountId,
            packageName: String,
            name: String,
            favorite: Boolean,
            installed: Long?,
            latest: Long?,
            updated: String?,
        ) = ApplicationSummary(
            identity = AppIdentity(account, packageName),
            name = name,
            accountLabel = if (account == ACCOUNT_A) "Team A" else "Team B",
            isFavorite = favorite,
            installedVersionCode = installed,
            latestVersionCode = latest,
            lastUpdatedAt = updated?.let(Instant::parse),
        )
    }
}
