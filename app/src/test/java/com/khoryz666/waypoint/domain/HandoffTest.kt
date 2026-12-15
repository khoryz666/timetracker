package com.khoryz666.waypoint.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HandoffTest {
    private val paste = """
        Final plan:
        <<<WAYPOINT_TRACK
        {
          "domain": "FUNDAMENTAL",
          "title": " Rust book ",
          "initialState": "read chapters 1-3",
          "goal": "finish 20 chapters and the exercises",
          "checkpoints": [{"title": "finish first 10 chapters", "by": "2027-01-15"}, {"title": "  "}, {"title": "halfway through exercises", "by": "null"}],
          "targetDate": "2027-03-01",
          "units": [{"title": "Ch 1"}, {"title": "Ch 2"}, {"title": "Ch 1"}, {"title": " "}],
          "planNotes": "3 chapters a week"
        }
        WAYPOINT_TRACK>>>
        Good luck!
    """.trimIndent()

    @Test
    fun `a well-formed paste parses, trims and de-duplicates`() {
        val draft = (parseHandoff(paste, Domain.FUNDAMENTAL, Lang.EN) as HandoffResult.Ok).draft
        assertEquals("Rust book", draft.title)
        assertEquals(listOf("Ch 1", "Ch 2"), draft.units)
        assertEquals(listOf(GoalCriterion("finish first 10 chapters", target = "2027-01-15"), GoalCriterion("halfway through exercises")), draft.goalCriteria)
        assertEquals(LocalDate.of(2027, 3, 1), draft.targetDate)
        assertEquals("3 chapters a week", draft.planNotes)
        assertTrue(draft.warnings.isEmpty())
    }

    @Test
    fun `old pastes with goalCriteria still parse`() {
        val old = "<<<WAYPOINT_TRACK {\"title\": \"x\", \"goal\": \"g\", \"goalCriteria\": [{\"label\": \"20 chapters\", \"target\": \"20\"}]} WAYPOINT_TRACK>>>"
        val draft = (parseHandoff(old, Domain.READING, Lang.EN) as HandoffResult.Ok).draft
        assertEquals(listOf(GoalCriterion("20 chapters", target = "20")), draft.goalCriteria)
    }

    @Test
    fun `domain mismatch warns and keeps the chosen domain`() {
        val draft = (parseHandoff(paste, Domain.READING, Lang.EN) as HandoffResult.Ok).draft
        assertEquals(Domain.READING, draft.domain)
        assertEquals(1, draft.warnings.size)
    }

    @Test
    fun `missing markers, broken JSON and empty goal fail with a reason`() {
        assertTrue(parseHandoff("{\"title\": \"x\"}", Domain.READING, Lang.EN) is HandoffResult.Failed)
        assertTrue(parseHandoff("<<<WAYPOINT_TRACK {\"title\": } WAYPOINT_TRACK>>>", Domain.READING, Lang.EN) is HandoffResult.Failed)
        val noGoal = (parseHandoff("<<<WAYPOINT_TRACK {\"title\": \"x\", \"goal\": \" \"} WAYPOINT_TRACK>>>", Domain.READING, Lang.EN) as HandoffResult.Failed)
        assertEquals("goal is empty", noGoal.reason)
    }

    @Test
    fun `units cap at 200 and a placeholder date is left empty`() {
        val units = (1..250).joinToString(",") { "{\"title\": \"P$it\"}" }
        val json = "<<<WAYPOINT_TRACK {\"title\": \"NC\", \"goal\": \"g\", \"targetDate\": \"YYYY-MM-DD or null\", \"units\": [$units]} WAYPOINT_TRACK>>>"
        val draft = (parseHandoff(json, Domain.FUNDAMENTAL, Lang.EN) as HandoffResult.Ok).draft
        assertEquals(200, draft.units.size)
        assertEquals(null, draft.targetDate)
        assertEquals(2, draft.warnings.size)
    }
}
