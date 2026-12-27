package com.tomasrepcik.shipwing.diagnostics.storage

import com.tomasrepcik.shipwing.platform.AppResult
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiagnosticStorageTest {
    @Test
    fun `Given an error when recorded then a new repository reads its redacted snapshot`() = runTest {
        // GIVEN
        val fixture = DiagnosticStorageFixture()
        val recorder = DiagnosticRecorder(fixture.dao, fixture.clock, backgroundScope)
        recorder.start()

        // WHEN
        recorder.record(fixture.issue)
        runCurrent()
        val reloaded = RoomDiagnosticRepository(fixture.dao, fixture.clock).observeIssues().first()

        // THEN
        val saved = (reloaded as AppResult.Success).value.single()
        assertEquals(fixture.clock.millis(), saved.recordedAt)
        assertEquals(fixture.issue, saved.issue)
        val writtenRows = fixture.dao.rows.value
        val serialized = writtenRows.single().issueJson
        assertFalse(serialized.contains("secret"))
    }

    @Test
    fun `Given errors reach thirty days when cleanup runs then they are removed without a new error`() = runTest {
        // GIVEN
        val fixture = DiagnosticStorageFixture()
        val recorder = DiagnosticRecorder(fixture.dao, fixture.clock, backgroundScope)
        recorder.start()
        recorder.record(fixture.issue)
        runCurrent()
        fixture.clock.now = fixture.clock.now.plus(Duration.ofDays(30))

        // WHEN
        advanceTimeBy(60_001)
        runCurrent()

        // THEN
        val rows = fixture.dao.rows.value
        assertTrue(rows.isEmpty())
    }

    @Test
    fun `Given expired records before startup when diagnostics open then expired records are hidden`() = runTest {
        // GIVEN
        val fixture = DiagnosticStorageFixture()
        val recorder = DiagnosticRecorder(fixture.dao, fixture.clock, backgroundScope)
        recorder.start()
        recorder.record(fixture.issue)
        runCurrent()
        recorder.stop()
        fixture.clock.now = fixture.clock.now.plus(Duration.ofDays(30))

        // WHEN
        val visible = RoomDiagnosticRepository(fixture.dao, fixture.clock).observeIssues().first()

        // THEN
        assertTrue((visible as AppResult.Success).value.isEmpty())
    }

    @Test
    fun `Given pending records when recording stops for erase then they cannot repopulate storage`() = runTest {
        // GIVEN
        val fixture = DiagnosticStorageFixture()
        val recorder = DiagnosticRecorder(fixture.dao, fixture.clock, backgroundScope)
        recorder.start()
        recorder.record(fixture.issue)

        // WHEN
        recorder.stop()
        recorder.record(fixture.issue)
        recorder.start()
        runCurrent()

        // THEN
        val rows = fixture.dao.rows.value
        assertTrue(rows.isEmpty())
    }

    @Test
    fun `Given storage fails when recording then recording recovers without recursive errors`() = runTest {
        // GIVEN
        val fixture = DiagnosticStorageFixture(failedWrites = 1)
        val recorder = DiagnosticRecorder(fixture.dao, fixture.clock, backgroundScope)
        recorder.start()

        // WHEN
        recorder.record(fixture.issue)
        runCurrent()
        recorder.record(fixture.issue)
        runCurrent()

        // THEN
        val rows = fixture.dao.rows.value
        assertEquals(1, rows.size)
    }
}
