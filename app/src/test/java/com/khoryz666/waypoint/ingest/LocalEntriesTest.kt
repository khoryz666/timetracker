package com.khoryz666.waypoint.ingest

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.domain.BalanceKind
import com.khoryz666.waypoint.domain.Domain
import com.khoryz666.waypoint.domain.EntryDraft
import com.khoryz666.waypoint.domain.EntryType
import com.khoryz666.waypoint.domain.FixedClock
import com.khoryz666.waypoint.domain.SleepSource
import com.khoryz666.waypoint.domain.TrackStatus
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class LocalEntriesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 15, 20, 0))
    private val date = LocalDate.of(2026, 12, 15)
    private val name = "entries-${UUID.randomUUID()}.db"

    @Before fun setUp() {
        context.deleteDatabase(name)
    }

    @After fun tearDown() {
        context.deleteDatabase(name)
    }

    private fun open(): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, name).allowMainThreadQueries().build()

    @Test
    fun `spending saves a negative delta at noon and undo soft-deletes it`() = runTest {
        var db = open()
        val saved = LocalEntries(db, clock).save(
            EntryDraft(type = EntryType.SPENDING, amountMinor = 950, note = "lunch", date = date),
        ) as SavedLocalEntry.Spending
        db.close()

        db = open()
        val row = db.balance().live().single()
        assertEquals(BalanceKind.DELTA, row.kind)
        assertEquals(-950L, row.amount)
        assertEquals("lunch", row.note)
        assertEquals(clock.at(date, LocalTime.NOON), row.occurredAt)

        LocalEntries(db, clock).undo(saved)
        assertTrue(db.balance().live().isEmpty())
        assertNotNull(db.balance().all().single().deletedAt)
        db.close()
    }

    @Test
    fun `sleep saves bed and wake times or falls back to total minutes, and undo removes it`() = runTest {
        var db = open()
        val saver = LocalEntries(db, clock)
        val withTimes = saver.save(EntryDraft(type = EntryType.SLEEP, date = date, bed = "23:00", wake = "06:30", minutes = 450)) as SavedLocalEntry.Sleep
        val minutesOnly = saver.save(EntryDraft(type = EntryType.SLEEP, date = date.minusDays(1), minutes = 430)) as SavedLocalEntry.Sleep
        db.close()

        db = open()
        val records = db.sleep().all().associateBy { it.date }
        val night = records.getValue(date)
        assertEquals(SleepSource.MANUAL, night.source)
        assertEquals(450, night.totalMin)
        assertEquals(clock.at(date.minusDays(1), LocalTime.of(23, 0)), night.bedAt)
        assertEquals(clock.at(date, LocalTime.of(6, 30)), night.wakeAt)
        val fallback = records.getValue(date.minusDays(1))
        assertEquals(430, fallback.totalMin)
        assertNotNull(fallback.bedAt)
        assertNotNull(fallback.wakeAt)
        assertEquals(430 * 60_000L, fallback.wakeAt!! - fallback.bedAt!!)

        val undo = LocalEntries(db, clock)
        undo.undo(withTimes)
        undo.undo(minutesOnly)
        assertTrue(db.sleep().all().isEmpty())
        db.close()
    }

    @Test
    fun `focus matches an active goal ignoring case and undo removes the session`() = runTest {
        var db = open()
        val trackId = db.tracks().insert(
            Track(domain = Domain.PROJECT, title = "The Game", status = TrackStatus.ACTIVE, createdAt = 1, updatedAt = 1),
        )
        val saved = LocalEntries(db, clock).save(
            EntryDraft(type = EntryType.FOCUS, title = "the game", minutes = 45),
        ) as SavedLocalEntry.Focus
        db.close()

        db = open()
        val session = db.sessions().all().single()
        assertEquals(trackId, session.trackId)
        assertEquals(clock.now(), session.endAt)
        assertEquals(clock.now() - 45 * 60_000L, session.startAt)

        LocalEntries(db, clock).undo(saved)
        assertTrue(db.sessions().all().isEmpty())
        db.close()
    }

    @Test
    fun `goal creates an active project track and undo deletes it`() = runTest {
        var db = open()
        val saved = LocalEntries(db, clock).save(
            EntryDraft(type = EntryType.GOAL, title = "publish one small game"),
        ) as SavedLocalEntry.Goal
        db.close()

        db = open()
        val track = db.tracks().get(saved.trackId)!!
        assertEquals(Domain.PROJECT, track.domain)
        assertEquals("publish one small game", track.title)
        assertEquals(TrackStatus.ACTIVE, track.status)
        assertEquals("", track.goal)
        assertEquals(clock.now(), track.createdAt)
        assertEquals(clock.now(), track.updatedAt)

        LocalEntries(db, clock).undo(saved)
        assertNull(db.tracks().get(saved.trackId))
        db.close()
    }
}
