package com.khoryz666.waypoint.ui.coach

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.BalanceEvent
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.Session
import com.khoryz666.waypoint.data.SleepRecord
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.BalanceKind
import com.khoryz666.waypoint.domain.Domain
import com.khoryz666.waypoint.domain.FixedClock
import com.khoryz666.waypoint.domain.LogKind
import com.khoryz666.waypoint.domain.MINUTE_MS
import com.khoryz666.waypoint.domain.ParseStatus
import com.khoryz666.waypoint.domain.SleepSource
import com.khoryz666.waypoint.domain.TrackStatus
import com.khoryz666.waypoint.domain.UnitStatus
import com.khoryz666.waypoint.fakes.testSettings
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class WeekSummaryRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 13, 21, 0))
    private val monday = LocalDate.of(2026, 12, 7)
    private fun at(day: Int, hour: Int) = clock.at(monday.plusDays(day.toLong()).atTime(hour, 0))

    @After fun tearDown() {
        db.close()
    }

    @Test
    fun `new entry types count as evidence when there are no legacy logs`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        val trackId = db.tracks().insert(Track(domain = Domain.PROJECT, title = "Game", status = TrackStatus.ACTIVE, createdAt = at(0, 8), updatedAt = 0))
        db.units().insert(TrackUnit(trackId = trackId, order = 0, title = "Step 1", scheduledFor = monday))
        db.sessions().insert(Session(trackId = trackId, startAt = at(0, 9), endAt = at(0, 9) + 45 * MINUTE_MS))
        db.sleep().put(SleepRecord(date = monday, bedAt = null, wakeAt = null, totalMin = 450, source = SleepSource.MANUAL))
        db.balance().insert(BalanceEvent(occurredAt = at(0, 12), kind = BalanceKind.DELTA, amount = -950, note = "lunch"))
        val summary = WeekSummaryRepository(db, settings, clock).currentWeek()
        assertEquals(3, summary.entries)
        assertEquals(3, summary.logIds.size)
        assertTrue(summary.logIds.isNotEmpty())
    }

    @Test
    fun `repository reads the week from Room using the profile week start`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        val trackId = db.tracks().insert(
            Track(domain = Domain.PROJECT, title = "Game", status = TrackStatus.ACTIVE, createdAt = at(0, 8), updatedAt = 0),
        )
        val doneDays = listOf(0, 1, 3, 4)
        doneDays.forEachIndexed { index, day ->
            db.units().insert(
                TrackUnit(
                    trackId = trackId, order = index, title = "Step ${index + 1}", status = UnitStatus.DONE,
                    doneAt = at(day, 10), scheduledFor = monday.plusDays(day.toLong()),
                ),
            )
        }
        db.units().insert(
            TrackUnit(trackId = trackId, order = 4, title = "Step 5", status = UnitStatus.TODO, scheduledFor = monday.plusDays(2)),
        )
        doneDays.forEachIndexed { index, day ->
            db.logs().insert(
                LogEntry(
                    trackId = trackId, kind = LogKind.REPORT, occurredAt = at(day, 11), createdAt = at(day, 11),
                    rawText = "secret diary $day", parseStatus = ParseStatus.CONFIRMED,
                ),
            )
        }
        db.sessions().insert(Session(trackId = trackId, startAt = at(0, 9), endAt = at(0, 9) + 45 * MINUTE_MS))
        db.sessions().insert(Session(trackId = trackId, startAt = at(4, 9), endAt = at(4, 9) + 30 * MINUTE_MS))
        listOf(430, 420, 320).forEachIndexed { i, min ->
            db.sleep().put(SleepRecord(date = monday.plusDays(i.toLong()), bedAt = null, wakeAt = null, totalMin = min, source = SleepSource.MANUAL))
        }
        db.balance().insert(BalanceEvent(occurredAt = at(6, 12), kind = BalanceKind.DELTA, amount = -950, note = "lunch"))
        db.balance().insert(BalanceEvent(occurredAt = at(0, 12), kind = BalanceKind.DELTA, amount = -2000, note = "book"))

        val summary = WeekSummaryRepository(db, settings, clock).currentWeek()
        assertEquals(monday, summary.from)
        assertEquals(LocalDate.of(2026, 12, 13), summary.to)
        assertEquals("Game", summary.goalTitle)
        assertEquals(4, summary.stepsDone)
        assertEquals(5, summary.stepsPlanned)
        assertEquals(75, summary.focusMin)
        assertEquals(4, summary.entries)
        assertEquals(4, summary.logIds.size)
        assertEquals(3, summary.sleepNights)
        assertEquals(390, summary.sleepAvgMin)
        assertEquals(950, summary.spendingTodayMinor)
        assertEquals(2950, summary.spendingMonthMinor)
        assertEquals(listOf("done", "done", "missed", "done", "done", "free", "free"), summary.rows.map { it.status })
        assertEquals(45, summary.rows[0].focusMin)
        assertEquals(320, summary.rows[2].sleepMin)

        // A different profile week start changes which seven days are read.
        settings.update { it.copy(profile = it.profile.copy(weekStart = java.time.DayOfWeek.SUNDAY)) }
        val sundayWeek = WeekSummaryRepository(db, settings, clock).currentWeek()
        assertEquals(LocalDate.of(2026, 12, 13), sundayWeek.from)
        assertEquals(LocalDate.of(2026, 12, 19), sundayWeek.to)
    }
}
