package com.khoryz666.waypoint.work

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.Nudges
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.Domain
import com.khoryz666.waypoint.domain.FixedClock
import com.khoryz666.waypoint.domain.TrackStatus
import com.khoryz666.waypoint.domain.UnitStatus
import com.khoryz666.waypoint.domain.CheckInPolicy
import com.khoryz666.waypoint.fakes.testSettings
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class CheckInTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 15, 21, 0))
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val today = LocalDate.of(2026, 12, 15)

    @After fun tearDown() = db.close()

    private suspend fun activeGoalWith(units: List<TrackUnit>): Long {
        val trackId = db.tracks().insert(
            Track(domain = Domain.PROJECT, title = "Publish game", status = TrackStatus.ACTIVE, createdAt = clock.now(), updatedAt = clock.now()),
        )
        db.units().insertAll(units.map { it.copy(trackId = trackId) })
        return trackId
    }

    @Test
    fun `open step posts once and stores lastCheckInDate`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        settings.update { it.copy(onboarded = true, nudges = Nudges()) }
        activeGoalWith(listOf(TrackUnit(trackId = 0, order = 0, title = "Draw", scheduledFor = today)))
        val sent = mutableListOf<Long>()
        val runner = CheckInRunner(db, settings, clock) { step, time, _ ->
            sent += step.id
            assertEquals(LocalTime.of(21, 0), time)
        }

        assertTrue(runner.run())
        assertEquals(1, sent.size)
        assertEquals(today, settings.current().lastCheckInDate)

        assertFalse(runner.run())
        assertEquals(1, sent.size)
    }

    @Test
    fun `silent when today's step is done`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        settings.update { it.copy(onboarded = true, nudges = Nudges()) }
        activeGoalWith(
            listOf(
                TrackUnit(trackId = 0, order = 0, title = "Draw", status = UnitStatus.DONE, doneAt = clock.now(), scheduledFor = today),
                TrackUnit(trackId = 0, order = 1, title = "Next", scheduledFor = today.plusDays(1)),
            ),
        )
        val sent = mutableListOf<Long>()
        val runner = CheckInRunner(db, settings, clock) { step, _, _ -> sent += step.id }

        assertFalse(runner.run())
        assertTrue(sent.isEmpty())
        assertNull(settings.current().lastCheckInDate)
        assertNull(CheckInPolicy.openTodayStep(db.units().all(), today, clock::dateOf))
    }

    @Test
    fun `switch off stops the check-in notification`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        settings.update { it.copy(onboarded = true, nudges = Nudges(eveningCheckIn = false)) }
        activeGoalWith(listOf(TrackUnit(trackId = 0, order = 0, title = "Draw", scheduledFor = today)))
        val sent = mutableListOf<Long>()
        val runner = CheckInRunner(db, settings, clock) { step, _, _ -> sent += step.id }

        assertFalse(runner.run())
        assertTrue(sent.isEmpty())
        assertNull(settings.current().lastCheckInDate)
    }

    @Test
    fun `next check-in defaults to 9 pm today then tomorrow`() {
        val before = FixedClock(LocalDateTime.of(2026, 12, 15, 20, 0))
        assertEquals(
            before.at(LocalDateTime.of(2026, 12, 15, 21, 0)),
            CheckInPolicy.nextCheckInAt(LocalTime.of(21, 0), before.now(), before),
        )
        val atTime = FixedClock(LocalDateTime.of(2026, 12, 15, 21, 0))
        assertEquals(
            atTime.at(LocalDateTime.of(2026, 12, 16, 21, 0)),
            CheckInPolicy.nextCheckInAt(LocalTime.of(21, 0), atTime.now(), atTime),
        )
        val custom = FixedClock(LocalDateTime.of(2026, 12, 15, 9, 0))
        assertEquals(
            custom.at(LocalDateTime.of(2026, 12, 15, 18, 30)),
            CheckInPolicy.nextCheckInAt(LocalTime.of(18, 30), custom.now(), custom),
        )
    }
}
