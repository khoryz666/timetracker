package com.khoryz666.waypoint.ui.review

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.SleepRecord
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.Domain
import com.khoryz666.waypoint.domain.FixedClock
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.ParseStatus
import com.khoryz666.waypoint.domain.ReviewDraft
import com.khoryz666.waypoint.domain.ReviewPeriod
import com.khoryz666.waypoint.domain.ReviewSource
import com.khoryz666.waypoint.domain.RoomSummary
import com.khoryz666.waypoint.domain.SleepSource
import com.khoryz666.waypoint.domain.TrackStatus
import com.khoryz666.waypoint.domain.UnitStatus
import com.khoryz666.waypoint.domain.WaypointJson
import com.khoryz666.waypoint.fakes.testSettings
import com.khoryz666.waypoint.llm.AiClient
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.llm.AiResult
import com.khoryz666.waypoint.ui.coach.WeekSummaryRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

private class ReviewFakeAi(var result: AiResult<String>) : AiClient {
    var calls = 0
    var lastUser = ""
    override suspend fun complete(system: String, user: String, maxTokens: Int, json: Boolean, model: String): AiResult<String> {
        calls++
        lastUser = user
        return result
    }
    override suspend fun testKey(key: String): AiResult<Unit> = AiResult.Ok(Unit)
}

@RunWith(RobolectricTestRunner::class)
class ReviewV4ServiceTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 13, 21, 0)) // Sunday
    private val monday = LocalDate.of(2026, 12, 7)
    private fun at(day: Int, hour: Int) = clock.at(monday.plusDays(day.toLong()).atTime(hour, 0))
    private val inMemory = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val dbName = "review-v4-${UUID.randomUUID()}.db"

    @After fun tearDown() {
        inMemory.close()
        context.deleteDatabase(dbName)
    }

    private suspend fun seed(db: AppDatabase, withData: Boolean = true) {
        if (!withData) return
        val trackId = db.tracks().insert(
            Track(domain = Domain.PROJECT, title = "Game", status = TrackStatus.ACTIVE, createdAt = at(0, 8), updatedAt = 0),
        )
        val doneDays = listOf(0, 1, 3, 4)
        doneDays.forEachIndexed { index, day ->
            db.units().insert(
                TrackUnit(
                    trackId = trackId, order = index, title = "Step ${index + 1}", status = UnitStatus.DONE,
                    doneAt = at(day, 10), scheduledFor = monday.plusDays(day.toLong()),
                ),
            )
        }
        db.units().insert(
            TrackUnit(trackId = trackId, order = 4, title = "Step 5", status = UnitStatus.TODO, scheduledFor = monday.plusDays(2)),
        )
        doneDays.forEachIndexed { index, day ->
            db.logs().insert(
                LogEntry(
                    trackId = trackId, occurredAt = at(day, 11), createdAt = at(day, 11),
                    rawText = "private diary secret", parseStatus = ParseStatus.CONFIRMED,
                ),
            )
        }
        db.sleep().put(SleepRecord(date = monday.plusDays(2), bedAt = null, wakeAt = null, totalMin = 320, source = SleepSource.MANUAL))
    }

    private suspend fun service(
        db: AppDatabase,
        settings: com.khoryz666.waypoint.data.SettingsStore,
        ai: AiClient,
    ) = ReviewV4Service(
        db = db,
        settings = settings,
        ai = ai,
        clock = clock,
        weeks = WeekSummaryRepository(db, settings, clock),
        store = ReviewV4Store(db, clock),
        statsJson = { start -> """{"start":"$start"}""" },
    )

    @Test
    fun `local review is generated from the Room summary with no AI call`() = runTest {
        seed(inMemory)
        val settings = testSettings(backgroundScope, tmp.root)
        val ai = ReviewFakeAi(AiResult.Ok("{}"))
        val loaded = service(inMemory, settings, ai).load()
        assertEquals(0, ai.calls)
        assertEquals(ReviewSource.LOCAL, loaded.writtenBy)
        assertFalse(loaded.saved)
        assertFalse(loaded.thin)
        assertEquals(4, loaded.summary.stepsDone)
        assertEquals(5, loaded.summary.stepsPlanned)
        assertEquals(4, loaded.summary.entries)
        assertTrue(loaded.draft.whatWorked.contains("4"))
        assertTrue(loaded.draft.whatGotInWay.contains("Wednesday"))
        assertTrue(loaded.draft.change.isNotBlank())
    }

    @Test
    fun `draft is editable before save then reloads from disk`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        val ai = ReviewFakeAi(AiResult.Ok("{}"))
        var disk = Room.databaseBuilder(context, AppDatabase::class.java, dbName).allowMainThreadQueries().build()
        seed(disk)
        val loaded = service(disk, settings, ai).load()
        val edited = ReviewDraft(
            whatWorked = "Edited work",
            whatGotInWay = "Edited obstacle",
            change = "Edited change",
        )
        val saved = service(disk, settings, ai).save(loaded, edited, loaded.writtenBy, Lang.EN)
        assertEquals(ReviewPeriod.WEEK, saved.period)
        assertEquals(monday, saved.start)
        assertEquals(LocalDate.of(2026, 12, 13), saved.end)
        assertEquals("Edited work", saved.whatWorked)
        assertEquals("Edited obstacle", saved.whatGotInWay)
        assertEquals("Edited change", saved.change)
        assertEquals("Edited change", saved.oneThingToFix)
        assertEquals(ReviewSource.LOCAL, saved.writtenBy)
        assertNotNull(saved.submittedAt)
        assertTrue(saved.stats.contains("2026-12-07"))
        disk.close()

        disk = Room.databaseBuilder(context, AppDatabase::class.java, dbName).allowMainThreadQueries().build()
        try {
            val reopened = service(disk, settings, ai).load()
            assertTrue(reopened.saved)
            assertEquals(ReviewSource.LOCAL, reopened.writtenBy)
            assertEquals(edited, reopened.draft)
            assertEquals(0, ai.calls)
        } finally {
            disk.close()
        }
    }

    @Test
    fun `too little data says so, skips AI and the wording survives reload`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        settings.setApiKey("sk-test")
        settings.update { it.copy(aiEnabled = true) }
        val ai = ReviewFakeAi(AiResult.Ok("""{"whatWorked":"x","whatGotInWay":"y","change":"z"}"""))
        val svc = service(inMemory, settings, ai)
        val loaded = svc.load()
        assertEquals(0, ai.calls)
        assertTrue(loaded.thin)
        assertTrue(loaded.thinMessage.contains("Too little"))
        assertTrue(loaded.draft.whatWorked.isEmpty())
        val saved = svc.save(loaded, loaded.draft, loaded.writtenBy, Lang.EN)
        assertTrue(saved.narrative.contains("Too little"))

        val reopened = svc.load()
        assertTrue(reopened.saved)
        assertTrue(reopened.thin)
        assertTrue(reopened.thinMessage.contains("Too little"))
    }

    @Test
    fun `AI review sends only the summary and rejects invented numbers with local fallback`() = runTest {
        seed(inMemory)
        val settings = testSettings(backgroundScope, tmp.root)
        settings.setApiKey("sk-test")
        settings.update { it.copy(aiEnabled = true) }
        val ai = ReviewFakeAi(
            AiResult.Ok("""{"whatWorked":"You finished 4 of 5 steps.","whatGotInWay":"You missed Wednesday.","change":"Keep Saturday as a spare day."}"""),
        )
        val loaded = service(inMemory, settings, ai).load()
        assertEquals(1, ai.calls)
        assertEquals(ReviewSource.AI, loaded.writtenBy)
        assertEquals(null, loaded.aiError)
        assertEquals("Keep Saturday as a spare day.", loaded.draft.change)
        val sentSummary = WaypointJson.decodeFromString(RoomSummary.serializer(), ai.lastUser)
        assertEquals(loaded.summary, sentSummary)
        assertFalse(ai.lastUser.contains("private diary secret"))

        val invented = ReviewFakeAi(
            AiResult.Ok("""{"whatWorked":"You finished 7 steps.","whatGotInWay":"You missed Wednesday.","change":"Rest."}"""),
        )
        val fallback = service(inMemory, settings, invented).load()
        assertEquals(AiError.BAD_RESPONSE, fallback.aiError)
        assertEquals(ReviewSource.LOCAL, fallback.writtenBy)
        assertTrue(fallback.draft.whatWorked.contains("4"))
    }

    @Test
    fun `AI off never calls the client even with a saved key`() = runTest {
        seed(inMemory)
        val settings = testSettings(backgroundScope, tmp.root)
        settings.setApiKey("sk-test")
        settings.update { it.copy(aiEnabled = false) }
        val ai = ReviewFakeAi(AiResult.Ok("{}"))
        val loaded = service(inMemory, settings, ai).load()
        assertEquals(0, ai.calls)
        assertEquals(ReviewSource.LOCAL, loaded.writtenBy)
    }
}
