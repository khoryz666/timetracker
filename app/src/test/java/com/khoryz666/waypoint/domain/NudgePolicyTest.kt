package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.data.Nudges
import com.khoryz666.waypoint.data.TrackUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class NudgePolicyTest {
    private val openStep = TrackUnit(trackId = 1, order = 0, title = "Draw", scheduledFor = LocalDate.of(2026, 12, 15))
    private val today = LocalDate.of(2026, 12, 15)

    @Test
    fun `small steps switch stops make smaller`() {
        assertTrue(NudgePolicy.makeSmallerEnabled(Nudges()))
        assertFalse(NudgePolicy.makeSmallerEnabled(Nudges(smallSteps = false)))
    }

    @Test
    fun `time and place switch stops after place cue and prompt`() {
        val on = Nudges()
        assertEquals("dinner, At the desk", NudgePolicy.afterPlaceCue(on, "dinner", "At the desk"))
        assertNotNull(NudgePolicy.timePlacePrompt(on, "dinner", "At the desk", Lang.EN))

        val off = Nudges(setTimePlace = false)
        assertNull(NudgePolicy.afterPlaceCue(off, "dinner", "At the desk"))
        assertNull(NudgePolicy.timePlacePrompt(off, "dinner", "At the desk", Lang.EN))
    }

    @Test
    fun `evening check-in switch stops the notification decision`() {
        val clock = FixedClock(LocalDateTime.of(2026, 12, 15, 21, 0))
        val on = CheckInPolicy.Gate(Nudges(), lastCheckInDate = null, today = today, now = clock.now(), clock = clock)
        assertEquals(openStep.id, on.shouldRunFor(listOf(openStep))?.id)

        val off = CheckInPolicy.Gate(Nudges(eveningCheckIn = false), lastCheckInDate = null, today = today, now = clock.now(), clock = clock)
        assertTrue(!NudgePolicy.checkInEnabled(off.nudges))
        assertNull(off.shouldRunFor(listOf(openStep)))
    }

    @Test
    fun `proof of work switch stops the proof prompt`() {
        assertTrue(NudgePolicy.proofPromptEnabled(Nudges()))
        assertEquals("it opens", NudgePolicy.proofPrompt(Nudges(), "it opens"))

        assertFalse(NudgePolicy.proofPromptEnabled(Nudges(proofOfWork = false)))
        assertNull(NudgePolicy.proofPrompt(Nudges(proofOfWork = false), "it opens"))
    }
}
