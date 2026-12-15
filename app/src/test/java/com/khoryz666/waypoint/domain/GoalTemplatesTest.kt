package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.data.TrackUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalTemplatesTest {
    @Test
    fun `templates and domains follow goal type`() {
        assertEquals(GoalType.GAME, GoalTemplates.typeFor("I want to get into making games"))
        assertEquals(Domain.PROJECT, GoalTemplates.domainFor("I want to get into making games"))
        assertEquals(GoalType.EXERCISE, GoalTemplates.typeFor("train for a 5k run"))
        assertEquals(Domain.EXERCISE, GoalTemplates.domainFor("train for a 5k run"))
        assertEquals(GoalType.READING, GoalTemplates.typeFor("finish reading a novel"))
        assertEquals(Domain.READING, GoalTemplates.domainFor("finish reading a novel"))
        assertEquals(GoalType.STUDY, GoalTemplates.typeFor("learn Spanish this year"))
        assertEquals(Domain.FUNDAMENTAL, GoalTemplates.domainFor("learn Spanish this year"))
        assertEquals(GoalType.MATH, GoalTemplates.typeFor("get better at calculus"))
        assertEquals(Domain.MATH, GoalTemplates.domainFor("get better at calculus"))
        assertEquals(GoalType.WRITING, GoalTemplates.typeFor("write a blog post"))
        assertEquals(Domain.PROJECT, GoalTemplates.domainFor("write a blog post"))
        assertEquals(GoalType.PROJECT, GoalTemplates.typeFor("organise my photos"))
        assertEquals(Domain.PROJECT, GoalTemplates.domainFor("organise my photos"))
        assertEquals(GoalType.GAME, GoalTemplates.typeFor("做一个小游戏"))
        assertEquals(GoalType.EXERCISE, GoalTemplates.typeFor("开始跑步"))
    }

    @Test
    fun `every goal type has finish lines and small steps in both languages`() {
        val ideas = listOf(
            "making games", "go running", "read a book", "write every day",
            "study for an exam", "solve math problems", "finish a project",
        )
        for (idea in ideas) {
            for (lang in Lang.entries) {
                val lines = GoalTemplates.finishLines(idea, lang)
                assertTrue("$idea/$lang lines", lines.size >= 3)
                assertTrue(lines.all { it.isNotBlank() })
                val steps = GoalTemplates.steps(idea, lang)
                assertTrue("$idea/$lang steps", steps.size >= 3)
                steps.forEach { step ->
                    assertTrue(step.title.isNotBlank())
                    assertTrue(step.proof.isNotBlank())
                    assertTrue(step.after.isNotBlank())
                    assertTrue(step.place.isNotBlank())
                    assertTrue((step.minutes ?: 0) in 1..120)
                }
            }
        }
    }

    @Test
    fun `game templates match the approved wireframe copy`() {
        val lines = GoalTemplates.finishLines("making games", Lang.EN)
        assertEquals(listOf("Publish one small game", "Finish three game tutorials", "Draw ten game characters"), lines)
        val steps = GoalTemplates.steps("making games", Lang.EN)
        assertEquals("Install the game engine", steps[0].title)
        assertEquals("it opens", steps[0].proof)
        assertEquals("25", steps[0].minutes.toString())
    }

    @Test
    fun `splitting keeps fields, order and both halves`() {
        val unit = TrackUnit(
            id = 5, trackId = 1, order = 2, title = "Learn the engine", proof = "notes",
            after = "dinner", place = "At the desk", minutes = 25, scheduledFor = LocalDate.of(2026, 12, 15),
        )
        val split = defaultSplit(unit, Lang.EN)
        assertEquals(12, split.firstMinutes)
        assertEquals(13, split.secondMinutes)
        assertEquals("Learn the engine (part 2)", split.secondTitle)
        val (first, second) = splitUnit(unit, split)
        assertEquals(5, first.id)
        assertEquals(2, first.order)
        assertEquals("Learn the engine", first.title)
        assertEquals("notes", first.proof)
        assertEquals("dinner", first.after)
        assertEquals("At the desk", first.place)
        assertEquals(12, first.minutes)
        assertEquals(LocalDate.of(2026, 12, 15), first.scheduledFor)
        assertEquals(0, second.id)
        assertEquals(3, second.order)
        assertEquals("Learn the engine (part 2)", second.title)
        assertEquals(13, second.minutes)
        assertEquals(LocalDate.of(2026, 12, 16), second.scheduledFor)
        assertFalse(first.id == second.id)
    }

    @Test
    fun `an overdue step stays current and is labelled late`() {
        val today = LocalDate.of(2026, 12, 17)
        val first = TrackUnit(id = 1, trackId = 1, order = 0, title = "Start", scheduledFor = LocalDate.of(2026, 12, 15))
        val second = TrackUnit(id = 2, trackId = 1, order = 1, title = "Next", scheduledFor = LocalDate.of(2026, 12, 18))
        val units = listOf(first, second)
        assertEquals(1L, currentStep(units)?.id)
        assertEquals("Late", stepTimingLabel(first, isCurrent = true, today = today, doneDate = null, lang = Lang.EN))
        assertEquals("Tomorrow", stepTimingLabel(second, isCurrent = false, today = today, doneDate = null, lang = Lang.EN))
        assertEquals("逾期", stepTimingLabel(first, isCurrent = true, today = today, doneDate = null, lang = Lang.ZH))
    }

    @Test
    fun `finished steps are skipped and next step follows order`() {
        val first = TrackUnit(id = 1, trackId = 1, order = 0, title = "One", status = UnitStatus.DONE)
        val second = TrackUnit(id = 2, trackId = 1, order = 1, title = "Two", status = UnitStatus.TODO)
        val third = TrackUnit(id = 3, trackId = 1, order = 2, title = "Three", status = UnitStatus.TODO)
        assertEquals(2L, currentStep(listOf(first, second, third))?.id)
        assertEquals(3L, nextStep(listOf(first, second, third), second)?.id)
        assertEquals(null, currentStep(listOf(first.copy(status = UnitStatus.WEAK))))
        assertEquals("Yesterday", stepTimingLabel(first, isCurrent = false, today = LocalDate.of(2026, 12, 16), doneDate = LocalDate.of(2026, 12, 15), lang = Lang.EN))
    }
}
