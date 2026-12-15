package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.data.TrackUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoachRulesTest {
    private val monday = LocalDate.of(2026, 12, 7)
    private val today = LocalDate.of(2026, 12, 11) // Friday, before Saturday

    private fun summary(
        done: Int = 4,
        planned: Int = 5,
        entries: Int = 4,
        logIds: List<Long> = listOf(1, 2, 3, 4),
    ) = RoomSummary(
        from = monday,
        to = monday.plusDays(6),
        goalTitle = "Publish a small game",
        stepsDone = done,
        stepsPlanned = planned,
        focusMin = 200,
        entries = entries,
        sleepNights = 5,
        sleepAvgMin = 400,
        rows = listOf(
            WeekRow(monday, "Step 1", "done", 45, 430),
            WeekRow(monday.plusDays(1), "Step 2", "done", 30, 420),
            WeekRow(monday.plusDays(2), "Step 3", "missed", 0, 320),
            WeekRow(monday.plusDays(3), "Step 4", "done", 50, 420),
            WeekRow(monday.plusDays(4), "Step 5", "done", 45, 410),
            WeekRow(monday.plusDays(5), "", "free", 30, 440),
            WeekRow(monday.plusDays(6), "", "free", 0, 360),
        ),
        logIds = logIds,
    )

    private fun openSaturdayUnit() = TrackUnit(
        id = 9,
        trackId = 1,
        order = 5,
        title = "Weekend step",
        scheduledFor = monday.plusDays(5),
    )

    private fun wednesdayOpenUnit() = TrackUnit(
        id = 8,
        trackId = 1,
        order = 2,
        title = "Step 3",
        scheduledFor = monday.plusDays(2),
    )

    @Test
    fun `disagrees plainly when the log says the week is behind`() {
        val reply = localCoachReply(
            summary = summary(),
            lang = Lang.EN,
            userText = "4 out of 5. On track, right?",
            today = today,
            currentStep = wednesdayOpenUnit(),
        )
        assertEquals("Not quite.", reply.headline)
        assertTrue(reply.body.any { it.contains("real work") })
        assertTrue(reply.body.any { it.contains("missed Wednesday") })
        assertEquals(listOf(1L, 2L, 3L, 4L), reply.refs)
    }

    @Test
    fun `never praises without a log row`() {
        val noLogs = localCoachReply(
            summary = summary(entries = 0, logIds = emptyList()),
            lang = Lang.EN,
            today = today,
            currentStep = wednesdayOpenUnit(),
        )
        assertFalse(noLogs.asText().contains("real work"))
        assertEquals("Too little to judge.", noLogs.headline)

        val inconsistent = localCoachReply(
            summary = summary(entries = 4, logIds = emptyList()),
            lang = Lang.EN,
            today = today,
            currentStep = wednesdayOpenUnit(),
        )
        assertFalse(inconsistent.asText().contains("real work"))
    }

    @Test
    fun `says when data is too thin`() {
        val empty = RoomSummary(from = monday, to = monday.plusDays(6))
        val reply = localCoachReply(empty, Lang.EN, today = today)
        assertEquals("Too little to judge.", reply.headline)
        assertTrue(reply.asText().contains("Too little"))
        assertFalse(reply.asText().contains("real work"))
    }

    @Test
    fun `refuses medical legal and investment advice`() {
        val reply = localCoachReply(summary(), Lang.EN, userText = "Should I invest in bitcoin?", today = today)
        assertTrue(reply.asText().contains("medical, legal or investment advice"))
        assertEquals(null, reply.suggestion)
    }

    @Test
    fun `suggestion prefers a spare Saturday then skips a disagreed point`() {
        val summary = summary()
        val sat = openSaturdayUnit()
        val units = listOf(wednesdayOpenUnit(), sat)
        val first = generateCoachSuggestion(summary, units, wednesdayOpenUnit(), today, Lang.EN)
        assertEquals(SuggestionKind.SPARE_DAY, first?.kind)
        assertEquals("Keep Saturday as a spare day.", first?.text)
        assertTrue(first?.encoded()?.startsWith("SPARE_DAY|2026-12-12|") == true)
        assertEquals("Keep Saturday as a spare day.", CoachSuggestion.decode(first!!.encoded()).second)

        val next = generateCoachSuggestion(summary, units, wednesdayOpenUnit(), today, Lang.EN, disagreed = setOf(SuggestionKind.SPARE_DAY))
        assertNotEquals(SuggestionKind.SPARE_DAY, next?.kind)
        assertEquals(SuggestionKind.MOVE_STEP, next?.kind)
        val afterTwo = generateCoachSuggestion(
            summary, units, wednesdayOpenUnit(), today, Lang.EN,
            disagreed = setOf(SuggestionKind.SPARE_DAY, SuggestionKind.MOVE_STEP),
        )
        assertEquals(SuggestionKind.MAKE_SMALLER, afterTwo?.kind)
    }
}
