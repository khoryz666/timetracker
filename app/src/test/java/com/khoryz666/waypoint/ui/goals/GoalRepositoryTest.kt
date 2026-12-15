package com.khoryz666.waypoint.ui.goals

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.domain.Domain
import com.khoryz666.waypoint.domain.FixedClock
import com.khoryz666.waypoint.domain.GoalTemplates
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.ProofKind
import com.khoryz666.waypoint.domain.StepPlan
import com.khoryz666.waypoint.domain.StepSplit
import com.khoryz666.waypoint.domain.TrackStatus
import com.khoryz666.waypoint.domain.UnitStatus
import com.khoryz666.waypoint.domain.currentStep
import com.khoryz666.waypoint.domain.stepTimingLabel
import com.khoryz666.waypoint.fakes.testSettings
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class GoalRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dbName = "goal-repo-test.db"
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 15, 9, 0))
    private val inMemory = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()

    @Before fun clean() {
        context.deleteDatabase(dbName)
    }

    @After fun tearDown() {
        inMemory.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `create goal sets active track, first step today and onboarded`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        val repo = GoalRepository(inMemory, clock, settings)
        val steps = GoalTemplates.steps("get into making games", Lang.EN)
        assertFalse(settings.current().onboarded)

        val id = repo.createGoal(
            title = "Publish one small game",
            finishLine = "Publish one small game",
            domain = Domain.PROJECT,
            targetDate = LocalDate.of(2027, 1, 10),
            steps = steps,
        )

        val track = inMemory.tracks().get(id)!!
        assertEquals(TrackStatus.ACTIVE, track.status)
        assertEquals("Publish one small game", track.title)
        assertEquals("Publish one small game", track.goal)
        assertEquals(LocalDate.of(2027, 1, 10), track.targetDate)
        assertEquals(Domain.PROJECT, track.domain)
        val units = inMemory.units().forTrack(id)
        assertEquals(3, units.size)
        assertEquals(listOf(0, 1, 2), units.map { it.order })
        assertEquals("Install the game engine", units[0].title)
        assertEquals("it opens", units[0].proof)
        assertEquals("dinner", units[0].after)
        assertEquals("At the desk", units[0].place)
        assertEquals(25, units[0].minutes)
        assertEquals(clock.today(), units[0].scheduledFor)
        assertTrue(settings.current().onboarded)
    }

    @Test
    fun `complete step with proof marks done and saves proof`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        val repo = GoalRepository(inMemory, clock, settings)
        val id = repo.createGoal("Finish", "Finish", Domain.PROJECT, null, sampleSteps())
        val units = inMemory.units().forTrack(id)

        val proof = repo.completeStep(units[0].id, ProofKind.LINE, "the app opened")
        assertEquals(ProofKind.LINE, proof?.kind)
        assertEquals("the app opened", proof?.value)
        val done = inMemory.units().get(units[0].id)!!
        assertEquals(UnitStatus.DONE, done.status)
        assertEquals(clock.now(), done.doneAt)
        assertEquals(listOf("the app opened"), inMemory.proofs().forStep(units[0].id).map { it.value })

        repo.completeStep(units[1].id, null, null)
        val doneNoProof = inMemory.units().get(units[1].id)!!
        assertEquals(UnitStatus.DONE, doneNoProof.status)
        assertEquals(clock.now(), doneNoProof.doneAt)
        assertTrue(inMemory.proofs().forStep(units[1].id).isEmpty())
    }

    @Test
    fun `splitting preserves order and keeps every step`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        val repo = GoalRepository(inMemory, clock, settings)
        val id = repo.createGoal(
            "Publish one small game",
            "Publish one small game",
            Domain.PROJECT,
            null,
            listOf(
                StepPlan("Install the engine", "it opens", "dinner", "At the desk", 25),
                StepPlan("Put a square on screen", "a screenshot", "dinner", "At the desk", 25),
                StepPlan("Move it with keys", "a 5-second clip", "dinner", "At the desk", 25),
            ),
        )
        val before = inMemory.units().forTrack(id)
        val parts = StepSplit(
            firstTitle = "Install the engine",
            firstProof = "the folder exists",
            firstAfter = "dinner",
            firstPlace = "At the desk",
            firstMinutes = 10,
            secondTitle = "Open a new project",
            secondProof = "it opens",
            secondAfter = "dinner",
            secondPlace = "At the desk",
            secondMinutes = 15,
        )
        val secondId = repo.splitStep(before[0], parts)
        val after = inMemory.units().forTrack(id)
        assertEquals(4, after.size)
        assertEquals(listOf(0, 1, 2, 3), after.map { it.order })
        assertEquals(listOf("Install the engine", "Open a new project", "Put a square on screen", "Move it with keys"), after.map { it.title })
        assertEquals(secondId, after[1].id)
        assertEquals(10, after[0].minutes)
        assertEquals("the folder exists", after[0].proof)
        assertEquals(15, after[1].minutes)
        assertEquals("it opens", after[1].proof)
        assertEquals(LocalDate.of(2026, 12, 16), after[1].scheduledFor)
        assertEquals(UnitStatus.TODO, after[0].status)
        assertEquals(25, after[2].minutes)
        assertEquals(25, after[3].minutes)
    }

    @Test
    fun `a missed day step stays current and is labelled late`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        val repo = GoalRepository(inMemory, clock, settings)
        val id = repo.createGoal("Finish", "Finish", Domain.PROJECT, null, sampleSteps())
        val first = inMemory.units().forTrack(id).first()
        assertEquals(LocalDate.of(2026, 12, 15), first.scheduledFor)

        clock.set(LocalDateTime.of(2026, 12, 17, 9, 0))
        val units = inMemory.units().forTrack(id)
        assertEquals(first.id, currentStep(units)?.id)
        assertEquals("Late", stepTimingLabel(units.first(), isCurrent = true, today = clock.today(), doneDate = null, lang = Lang.EN))
    }

    @Test
    fun `goal and steps persist after database reopen`() = runTest {
        val disk = Room.databaseBuilder(context, AppDatabase::class.java, dbName).allowMainThreadQueries().build()
        val settings = testSettings(backgroundScope, tmp.root)
        val repo = GoalRepository(disk, clock, settings)
        val id = repo.createGoal(
            title = "Run 5 km",
            finishLine = "Run 5 km without stopping",
            domain = Domain.EXERCISE,
            targetDate = LocalDate.of(2027, 2, 1),
            steps = GoalTemplates.steps("run 5 km", Lang.EN),
        )
        val before = disk.units().forTrack(id)
        disk.close()

        val reopened = Room.databaseBuilder(context, AppDatabase::class.java, dbName).allowMainThreadQueries().build()
        try {
            val track = reopened.tracks().get(id)!!
            val units = reopened.units().forTrack(id)
            assertEquals(TrackStatus.ACTIVE, track.status)
            assertEquals("Run 5 km", track.title)
            assertEquals(LocalDate.of(2027, 2, 1), track.targetDate)
            assertEquals(before.size, units.size)
            assertEquals(before.map { it.title }, units.map { it.title })
            assertEquals(before.map { it.order }, units.map { it.order })
            assertEquals(clock.today(), units.first().scheduledFor)
        } finally {
            reopened.close()
        }
    }

    private fun sampleSteps() = listOf(
        StepPlan("Install the engine", "it opens", "dinner", "At the desk", 25),
        StepPlan("Put a square on screen", "a screenshot", "dinner", "At the desk", 25),
        StepPlan("Move it with keys", "a 5-second clip", "dinner", "At the desk", 25),
    )
}
