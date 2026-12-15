package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.data.BalanceEvent
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.Session
import com.khoryz666.waypoint.data.SleepRecord
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class WeekReviewTest {
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 13, 21, 0))
    private val monday = LocalDate.of(2026, 12, 7)
    private fun at(day: Int, hour: Int) = clock.at(monday.plusDays(day.toLong()).atTime(hour, 0))

    private fun sampleInput(): WeekSummaryInput {
        val track = Track(1, Domain.PROJECT, "Publish a small game", TrackStatus.ACTIVE, createdAt = at(0, 8), updatedAt = 0)
        val doneDays = listOf(0, 1, 3, 4)
        val units = (0..4).map { i ->
            TrackUnit(
                id = (i + 1).toLong(),
                trackId = 1,
                order = i,
                title = "Step ${i + 1}",
                status = if (i in doneDays) UnitStatus.DONE else UnitStatus.TODO,
                doneAt = if (i in doneDays) at(i, 10) else null,
                scheduledFor = monday.plusDays(i.toLong()),
                minutes = 25,
            )
        }
        val logs = doneDays.mapIndexed { index, day ->
            LogEntry(
                id = (10 + index).toLong(),
                trackId = 1,
                kind = LogKind.REPORT,
                occurredAt = at(day, 11),
                createdAt = at(day, 11),
                rawText = "private note $day",
                parseStatus = ParseStatus.CONFIRMED,
            )
        } + LogEntry(id = 99, trackId = 1, occurredAt = at(6, 11), createdAt = at(6, 11), parseStatus = ParseStatus.CONFIRMED)
        val sleepMinutes = listOf(430, 420, 320, 420, 410, 440, 360)
        val sleep = sleepMinutes.mapIndexed { day, min ->
            SleepRecord(date = monday.plusDays(day.toLong()), bedAt = null, wakeAt = null, totalMin = min, source = SleepSource.MANUAL)
        }
        val sessions = listOf(
            Session(trackId = 1, startAt = at(0, 9), endAt = at(0, 9) + 45 * MINUTE_MS),
            Session(trackId = 1, startAt = at(1, 9), endAt = at(1, 9) + 30 * MINUTE_MS),
            Session(trackId = 1, startAt = at(3, 9), endAt = at(3, 9) + 50 * MINUTE_MS),
            Session(trackId = 1, startAt = at(4, 9), endAt = at(4, 9) + 45 * MINUTE_MS),
            Session(trackId = 1, startAt = at(5, 9), endAt = at(5, 9) + 30 * MINUTE_MS),
        )
        val balance = listOf(
            BalanceEvent(1, at(6, 12), BalanceKind.DELTA, -950, note = "lunch"),
            BalanceEvent(2, at(0, 12), BalanceKind.DELTA, -5000, note = "book"),
            BalanceEvent(3, at(6, 13), BalanceKind.DELTA, -100, note = "deleted").copy(deletedAt = clock.now()),
            BalanceEvent(4, at(6, 14), BalanceKind.SET, 9000),
        )
        return WeekSummaryInput(monday, monday.plusDays(7), listOf(track), units, logs, sessions, sleep, balance, clock.now())
    }

    @Test
    fun `week summary computes rows, totals, spending and log ids from room rows`() {
        val s = buildWeekSummary(sampleInput(), clock)
        assertEquals(monday, s.from)
        assertEquals(LocalDate.of(2026, 12, 13), s.to)
        assertEquals("Publish a small game", s.goalTitle)
        assertEquals(4, s.stepsDone)
        assertEquals(5, s.stepsPlanned)
        assertEquals(200, s.focusMin)
        assertEquals(5, s.entries)
        assertEquals(7, s.sleepNights)
        assertEquals(400, s.sleepAvgMin)
        assertEquals(950, s.spendingTodayMinor)
        assertEquals(5950, s.spendingMonthMinor)
        assertEquals(listOf(10L, 11L, 12L, 13L, 99L), s.logIds)
        assertEquals(listOf("done", "done", "missed", "done", "done", "free", "free"), s.rows.map { it.status })
        assertEquals("Step 3", s.rows[2].step)
        assertEquals(0, s.rows[2].focusMin)
        assertEquals(320, s.rows[2].sleepMin)
        assertEquals(45, s.rows[0].focusMin)
        assertEquals(30, s.rows[5].focusMin)
        assertTrue(400 in s.numbers())
        assertTrue(200 in s.numbers())
    }

    @Test
    fun `review headline and week range match the wireframe copy`() {
        assertEquals("Four of five", reviewHeadline(4, 5, Lang.EN))
        assertEquals("7 to 13 December", formatWeekRange(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13), Lang.EN))
        assertEquals("30 November to 6 December", formatWeekRange(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6), Lang.EN))
        assertEquals("Mon", shortWeekday(LocalDate.of(2026, 12, 7), Lang.EN))
        assertEquals("周三", shortWeekday(LocalDate.of(2026, 12, 9), Lang.ZH))
        assertEquals("12月7日至13日", formatWeekRange(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13), Lang.ZH))
    }

    @Test
    fun `local review draft comes from the summary and says when data is too thin`() {
        val s = buildWeekSummary(sampleInput(), clock)
        val draft = localReviewDraft(s, emptyList(), null, clock.today(), Lang.EN)
        assertFalse(draft.thin)
        assertTrue(draft.whatWorked.contains("4"))
        assertTrue(draft.whatGotInWay.contains("Wednesday"))
        assertTrue(draft.whatGotInWay.contains("short night"))
        assertTrue(draft.change.isNotBlank())

        val empty = RoomSummary(from = monday, to = monday.plusDays(6))
        val thin = localReviewDraft(empty, emptyList(), null, clock.today(), Lang.EN)
        assertTrue(thin.thin)
        assertTrue(thin.whatWorked.isEmpty() && thin.change.isEmpty())
        assertTrue(thinReviewMessage(Lang.EN).contains("Too little"))
    }

    @Test
    fun `week without sleep keeps sleep average null`() {
        val input = sampleInput().let { WeekSummaryInput(it.from, it.until, it.tracks, it.units, it.logs, it.sessions, emptyList(), it.balance, it.now) }
        val s = buildWeekSummary(input, clock)
        assertEquals(0, s.sleepNights)
        assertNull(s.sleepAvgMin)
    }
}
