package com.khoryz666.waypoint.llm

import com.khoryz666.waypoint.domain.RoomSummary
import com.khoryz666.waypoint.domain.WeekRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AiValidationTest {
    private val summary = RoomSummary(
        from = LocalDate.of(2026, 12, 7),
        to = LocalDate.of(2026, 12, 13),
        goalTitle = "Rust book",
        stepsDone = 2,
        stepsPlanned = 5,
        focusMin = 90,
        entries = 3,
        sleepNights = 4,
        sleepAvgMin = 420,
        spendingTodayMinor = 950,
        spendingMonthMinor = 120_000,
        rows = listOf(WeekRow(LocalDate.of(2026, 12, 7), "Ch 1", "done", 30, 410)),
    )

    @Test
    fun `numbers that appear in the summary pass`() {
        val prose = "You finished 2 of 5 steps, focused 90 minutes, and spent 9 today."
        assertEquals(AiResult.Ok(prose), checkRoomNumbers(prose, summary))
        assertEquals(AiResult.Ok("You finished 2 of 5 steps."), checkRoomNumbers("You finished 2 of 5 steps.", summary))
    }

    @Test
    fun `an invented number is BAD_RESPONSE`() {
        val result = checkRoomNumbers("You finished 7 steps this week.", summary)
        assertEquals(AiError.BAD_RESPONSE, (result as AiResult.Err).error)
        assertTrue(result.detail!!.contains("7"))
        assertEquals(setOf("7", "8"), inventedNumbers("7 steps and 8 minutes", summary))
    }

    @Test
    fun `decimal and date numbers are checked too`() {
        val invented = inventedNumbers("On 2026-12-08 you did 3.5 hours.", summary)
        assertTrue("2026" in invented)
        assertTrue("12" in invented)
        assertTrue("8" in invented)
        assertTrue("3.5" in invented)
    }

    @Test
    fun `an earlier AI error is preserved`() {
        val err = AiResult.Err(AiError.RATE_LIMIT)
        assertEquals(err, err.checkRoomNumbers(summary))
    }
}
