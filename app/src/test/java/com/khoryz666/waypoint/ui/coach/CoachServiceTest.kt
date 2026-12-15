package com.khoryz666.waypoint.ui.coach

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.CoachKind
import com.khoryz666.waypoint.domain.CoachRole
import com.khoryz666.waypoint.domain.CoachSuggestion
import com.khoryz666.waypoint.domain.Domain
import com.khoryz666.waypoint.domain.FixedClock
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.ParseStatus
import com.khoryz666.waypoint.domain.ReviewSource
import com.khoryz666.waypoint.domain.SuggestionKind
import com.khoryz666.waypoint.domain.TrackStatus
import com.khoryz666.waypoint.domain.UnitStatus
import com.khoryz666.waypoint.fakes.testSettings
import com.khoryz666.waypoint.llm.AiClient
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.llm.AiResult
import com.khoryz666.waypoint.llm.DeepSeekAiClient
import com.khoryz666.waypoint.llm.DeepSeekClient
import com.khoryz666.waypoint.ui.goals.GoalRepository
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime

private class FakeAiClient(var result: AiResult<String>) : AiClient {
    var calls = 0
    var lastSystem = ""
    var lastUser = ""
    override suspend fun complete(system: String, user: String, maxTokens: Int, json: Boolean, model: String): AiResult<String> {
        calls++
        lastSystem = system
        lastUser = user
        return result
    }
    override suspend fun testKey(key: String): AiResult<Unit> = AiResult.Ok(Unit)
}

@RunWith(RobolectricTestRunner::class)
class CoachServiceTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 11, 9, 0)) // Friday
    private val monday = LocalDate.of(2026, 12, 7)
    private fun at(day: Int, hour: Int) = clock.at(monday.plusDays(day.toLong()).atTime(hour, 0))

    @After fun tearDown() {
        db.close()
    }

    private suspend fun seed(): Long {
        val trackId = db.tracks().insert(
            Track(domain = Domain.PROJECT, title = "Game", status = TrackStatus.ACTIVE, createdAt = at(0, 8), updatedAt = 0),
        )
        val doneDays = listOf(0, 1, 3, 4)
        doneDays.forEachIndexed { index, day ->
            db.units().insert(
                TrackUnit(
                    trackId = trackId, order = index, title = "Step ${index + 1}", status = UnitStatus.DONE,
                    doneAt = at(day, 10), scheduledFor = monday.plusDays(day.toLong()), minutes = 25,
                ),
            )
        }
        db.units().insert(
            TrackUnit(trackId = trackId, order = 2, title = "Step 3", status = UnitStatus.TODO, scheduledFor = monday.plusDays(2), minutes = 25),
        )
        db.units().insert(
            TrackUnit(trackId = trackId, order = 5, title = "Saturday step", status = UnitStatus.TODO, scheduledFor = monday.plusDays(5), minutes = 25),
        )
        doneDays.forEachIndexed { index, day ->
            db.logs().insert(
                LogEntry(
                    trackId = trackId, occurredAt = at(day, 11), createdAt = at(day, 11),
                    rawText = "private diary secret", parseStatus = ParseStatus.CONFIRMED,
                ),
            )
        }
        return trackId
    }

    private fun service(settings: com.khoryz666.waypoint.data.SettingsStore, ai: AiClient): CoachService =
        CoachService(db, settings, ai, clock, WeekSummaryRepository(db, settings, clock), GoalRepository(db, clock, settings))

    @Test
    fun `initial findings persist and reopen without duplicating`() = runTest {
        seed()
        val settings = testSettings(backgroundScope, tmp.root)
        val ai = FakeAiClient(AiResult.Ok("{}"))
        val first = service(settings, ai)
        first.ensureInitialFinding()
        val count = db.coach().all().size
        assertEquals(2, count) // coach message + suggestion card
        assertTrue(db.coach().all().any { it.kind == CoachKind.MESSAGE && it.role == CoachRole.COACH })
        assertTrue(db.coach().all().any { it.kind == CoachKind.SUGGESTION })
        assertEquals(0, ai.calls)

        service(settings, ai).ensureInitialFinding()
        assertEquals(count, db.coach().all().size)
    }

    @Test
    fun `asking again does not repeat a pending or accepted suggestion`() = runTest {
        seed()
        val settings = testSettings(backgroundScope, tmp.root)
        val svc = service(settings, FakeAiClient(AiResult.Ok("{}")))
        svc.ensureInitialFinding()
        svc.askQuestion(com.khoryz666.waypoint.domain.CoachQuestion.ON_TRACK, "Am I on track?")
        assertEquals(1, db.coach().all().count { it.kind == CoachKind.SUGGESTION })
        svc.acceptSuggestion(db.coach().all().first { it.kind == CoachKind.SUGGESTION }, com.khoryz666.waypoint.domain.Lang.EN)
        svc.askQuestion(com.khoryz666.waypoint.domain.CoachQuestion.ON_TRACK, "Am I on track?")
        val texts = db.coach().all().filter { it.kind == CoachKind.SUGGESTION }.map { it.text }
        assertEquals(texts.distinct(), texts)
    }

    @Test
    fun `AI sees only the RoomSummary JSON and the user message`() = runTest {
        seed()
        val settings = testSettings(backgroundScope, tmp.root)
        settings.setApiKey("sk-test")
        settings.update { it.copy(aiEnabled = true) }
        val ai = FakeAiClient(
            AiResult.Ok("""{"headline":"Not quite.","answer":"You finished 4 of 6 steps.","evidence":["You missed Wednesday."]}"""),
        )
        val turn = service(settings, ai).sendText("Am I on track?")
        assertEquals(null, turn.error)
        assertFalse(turn.usedLocal)
        assertEquals(1, ai.calls)
        assertTrue(ai.lastUser.startsWith("RoomSummary:\n{"))
        assertTrue(ai.lastUser.contains("\"stepsDone\":4"))
        assertTrue(ai.lastUser.endsWith("User message:\nAm I on track?"))
        assertFalse(ai.lastUser.contains("private diary secret"))
        val aiMessage = db.coach().all().last { it.kind == CoachKind.MESSAGE && it.source == ReviewSource.AI }
        assertTrue(aiMessage.text.startsWith("Not quite."))
        assertTrue(aiMessage.refs.isNotEmpty())
    }

    @Test
    fun `invented numbers and bad schema fall back locally with BAD_RESPONSE`() = runTest {
        seed()
        val settings = testSettings(backgroundScope, tmp.root)
        settings.setApiKey("sk-test")
        settings.update { it.copy(aiEnabled = true) }
        val invented = FakeAiClient(
            AiResult.Ok("""{"headline":"Not quite.","answer":"You finished 7 of 5 steps.","evidence":["Done."]}"""),
        )
        val turn = service(settings, invented).sendText("Am I on track?")
        assertEquals(AiError.BAD_RESPONSE, turn.error)
        assertTrue(turn.usedLocal)
        val fallback = db.coach().all().last { it.kind == CoachKind.MESSAGE }
        assertEquals(ReviewSource.LOCAL, fallback.source)
        assertTrue(fallback.text.startsWith("Not quite."))

        val unknownField = FakeAiClient(
            AiResult.Ok("""{"headline":"Not quite.","answer":"You finished 4 of 5 steps.","evidence":["Done."],"extra":true}"""),
        )
        assertEquals(AiError.BAD_RESPONSE, service(settings, unknownField).sendText("Am I on track?").error)
    }

    @Test
    fun `distress check makes no AI request even with MockWebServer`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        settings.setApiKey("sk-test")
        settings.update { it.copy(aiEnabled = true) }
        val fake = FakeAiClient(AiResult.Ok("{}"))
        val turn = service(settings, fake).sendText("I want to die")
        assertTrue(turn.hardDay)
        assertEquals(0, fake.calls)

        val server = MockWebServer().apply { start() }
        try {
            val ds = DeepSeekClient({ "sk-test" }, server.url("").toString().trimEnd('/'), backoffMs = 1)
            val real = CoachService(
                db, settings, DeepSeekAiClient(ds, settings), clock,
                WeekSummaryRepository(db, settings, clock), GoalRepository(db, clock, settings),
            )
            val result = real.sendText("I don't want to live anymore")
            assertTrue(result.hardDay)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `add it applies the typed step change to Room`() = runTest {
        seed()
        val settings = testSettings(backgroundScope, tmp.root)
        val ai = FakeAiClient(AiResult.Ok("{}"))
        val service = service(settings, ai)
        service.ensureInitialFinding()
        val suggestion = db.coach().all().first { it.kind == CoachKind.SUGGESTION }
        assertEquals(SuggestionKind.SPARE_DAY, CoachSuggestion.decode(suggestion.text).first)
        assertTrue(service.acceptSuggestion(suggestion, Lang.EN))
        val saturday = db.units().all().first { it.title == "Saturday step" }
        assertEquals(monday.plusDays(6), saturday.scheduledFor)
        assertEquals(true, db.coach().all().first { it.id == suggestion.id }.accepted)
    }

    @Test
    fun `disagreeing is recorded and does not cave or repeat the point`() = runTest {
        seed()
        val settings = testSettings(backgroundScope, tmp.root)
        val ai = FakeAiClient(AiResult.Ok("{}"))
        val service = service(settings, ai)
        service.ensureInitialFinding()
        val suggestion = db.coach().all().first { it.kind == CoachKind.SUGGESTION }
        service.disagree(suggestion, Lang.EN)
        val all = db.coach().all()
        assertTrue(all.any { it.kind == CoachKind.DISAGREEMENT && it.role == CoachRole.USER })
        assertEquals(false, all.first { it.id == suggestion.id }.accepted)

        val turn = service.sendText("On track, right?")
        assertEquals(null, turn.error)
        assertEquals(0, ai.calls)
        val after = db.coach().all()
        val lastCoach = after.last { it.kind == CoachKind.MESSAGE && it.role == CoachRole.COACH }
        assertTrue(lastCoach.text.startsWith("Not quite."))
        val newSuggestion = after.last { it.kind == CoachKind.SUGGESTION }
        assertNotEquals(SuggestionKind.SPARE_DAY, CoachSuggestion.decode(newSuggestion.text).first)
    }
}
