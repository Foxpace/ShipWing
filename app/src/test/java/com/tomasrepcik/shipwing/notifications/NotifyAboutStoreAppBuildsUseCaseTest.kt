package com.tomasrepcik.shipwing.notifications

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.storeapps.UNLISTED
import com.tomasrepcik.shipwing.testing.StoreAppBuildNotificationsFixture
import com.tomasrepcik.shipwing.testing.TestFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotifyAboutStoreAppBuildsUseCaseTest {
    private val fixture = StoreAppBuildNotificationsFixture()
    private val apps = fixture.apps
    private val internal = TestFixtures.build()
    private val production = internal.copy(track = "production", trackType = TrackType.PRODUCTION, versionCode = 41)
    private val key = internal.id

    @Test
    fun `Given duplicate internal builds and no saved lane when notified then one update is published`() = runTest {
        // GIVEN
        val keys = listOf(key, key)

        // WHEN
        val result = fixture.notify(keys)

        // THEN
        assertEquals(AppResult.Success(Unit), result)
        assertEquals(listOf(key), fixture.published)
        assertEquals(setOf(key), fixture.handled)
    }

    @Test
    fun `Given an already handled build when notified then loading and publication are skipped`() = runTest {
        // GIVEN
        fixture.handled += key

        // WHEN
        val result = fixture.notify(listOf(key))

        // THEN
        assertEquals(AppResult.Success(Unit), result)
        assertTrue(apps.observedDetails.isEmpty())
        assertTrue(fixture.published.isEmpty())
    }

    @Test
    fun `Given production and a higher internal build when no lane is saved then only production is sent`() = runTest {
        // GIVEN
        apps.builds.value = AppResult.Success(listOf(internal, production))

        // WHEN
        fixture.notify(listOf(key, production.id))

        // THEN
        assertEquals(listOf(production.id), fixture.published)
        assertEquals(listOf(internal.storeAppPackageId), apps.observedDetails)
    }

    @Test
    fun `Given a custom lane when updates arrive then only the exact selected lane is sent`() = runTest {
        // GIVEN
        val custom = internal.copy(track = "QA group", trackType = TrackType.CLOSED)
        apps.builds.value = AppResult.Success(listOf(custom, production))
        apps.settings.selectTrack(custom.storeAppPackageId, custom.track)

        // WHEN
        fixture.notify(listOf(custom.id, production.id))

        // THEN
        assertEquals(listOf(custom.id), fixture.published)
    }

    @Test
    fun `Given a manual lookup when a new build arrives then only published builds determine the lane`() = runTest {
        // GIVEN
        val lookup = internal.copy(track = "manual", lifecycleStatus = "available", versionCode = 99)
        apps.builds.value = AppResult.Success(listOf(lookup, internal))

        // WHEN
        fixture.notify(listOf(key, lookup.id))

        // THEN
        assertEquals(listOf(key), fixture.published)
    }

    @Test
    fun `Given a retired update when pending notifications run then only the current build is sent`() = runTest {
        // GIVEN
        val retired = internal.copy(versionCode = 43, lifecycleStatus = UNLISTED)
        apps.builds.value = AppResult.Success(listOf(internal, retired))

        // WHEN
        fixture.notify(listOf(retired.id, key))

        // THEN
        assertEquals(listOf(key), fixture.published)
        assertEquals(setOf(retired.id, key), fixture.handled)
    }

    @Test
    fun `Given no installed app when notified then nothing is published`() = runTest {
        // GIVEN
        apps.applications.value = AppResult.Success(listOf(TestFixtures.storeAppPackage(installedVersionCode = null)))
        // WHEN
        fixture.notify(listOf(key))
        // THEN
        assertTrue(fixture.published.isEmpty())
    }

    @Test
    fun `Given a newer installed version when notified then nothing is published`() = runTest {
        // GIVEN
        apps.applications.value = AppResult.Success(listOf(TestFixtures.storeAppPackage(installedVersionCode = 45)))
        // WHEN
        fixture.notify(listOf(key))
        // THEN
        assertTrue(fixture.published.isEmpty())
    }

    @Test
    fun `Given settings cannot be read when notified then failure is preserved without marking handled`() = runTest {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.STORAGE, "unavailable"))
        apps.settings.selectedTracks.value = failure
        // WHEN
        val result = fixture.notify(listOf(key))
        // THEN
        assertEquals(failure, result)
        assertTrue(fixture.handled.isEmpty())
    }

    @Test
    fun `Given two new builds when the first publication fails then only that build is retried`() = runTest {
        // GIVEN
        val newer = internal.copy(versionCode = 43)
        apps.builds.value = AppResult.Success(listOf(internal, newer))
        fixture.failFirstPublication(key)

        // WHEN
        val first = fixture.notify(listOf(key, newer.id))
        val second = fixture.notify(emptyList())

        // THEN
        assertTrue(first is AppResult.Failure)
        assertEquals(AppResult.Success(Unit), second)
        assertEquals(listOf(key, newer.id, key), fixture.published)
        assertEquals(setOf(key, newer.id), fixture.handled)
    }
}
