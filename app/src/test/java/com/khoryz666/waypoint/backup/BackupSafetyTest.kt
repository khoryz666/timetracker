package com.khoryz666.waypoint.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.BalanceEvent
import com.khoryz666.waypoint.data.CoachMessage
import com.khoryz666.waypoint.data.DayAssignment
import com.khoryz666.waypoint.data.DayType
import com.khoryz666.waypoint.data.Feedback
import com.khoryz666.waypoint.data.GitCommit
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.NextStep
import com.khoryz666.waypoint.data.PrivateNote
import com.khoryz666.waypoint.data.Proof
import com.khoryz666.waypoint.data.Review
import com.khoryz666.waypoint.data.ReviewQuestion
import com.khoryz666.waypoint.data.Session
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.data.SleepRecord
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.data.UsageRecord
import com.khoryz666.waypoint.domain.BalanceKind
import com.khoryz666.waypoint.domain.CoachKind
import com.khoryz666.waypoint.domain.CoachRole
import com.khoryz666.waypoint.domain.Domain
import com.khoryz666.waypoint.domain.FixedClock
import com.khoryz666.waypoint.domain.ParseStatus
import com.khoryz666.waypoint.domain.ProofKind
import com.khoryz666.waypoint.domain.ReviewPeriod
import com.khoryz666.waypoint.domain.ReviewSource
import com.khoryz666.waypoint.domain.SleepSource
import com.khoryz666.waypoint.domain.UnitStatus
import com.khoryz666.waypoint.fakes.testSettings
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class BackupSafetyTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val sourceDb = newDb()
    private val targetDb = newDb()
    private val server = MockWebServer().apply { start() }
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 15, 9, 0), ZoneId.of("UTC"))
    private val iterations = 1_000

    @After fun tearDown() {
        sourceDb.close()
        targetDb.close()
        server.shutdown()
    }

    private fun newDb() = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()

    private fun serve(bytes: ByteArray) {
        server.enqueue(MockResponse().setBody(Buffer().write(bytes)))
    }

    private fun manager(db: AppDatabase, settings: SettingsStore) =
        BackupManager(db, DriveClient(server.url("/").toString()), settings, clock, "4.0.0", iterations)

    private suspend fun seedV2(db: AppDatabase) {
        val trackId = db.tracks().insert(
            Track(domain = Domain.READING, title = "SECRET_TITLE_MARKER", status = com.khoryz666.waypoint.domain.TrackStatus.ACTIVE, createdAt = 10, updatedAt = 20),
        )
        val unitId = db.units().insert(
            TrackUnit(
                trackId = trackId, order = 0, title = "Read ch 1", status = UnitStatus.DONE, doneAt = 30,
                proof = "SECRET_PROOF_MARKER", after = "dinner", place = "desk", minutes = 15, scheduledFor = LocalDate.of(2026, 12, 20),
            ),
        )
        val logId = db.logs().insert(
            LogEntry(trackId = trackId, occurredAt = 40, createdAt = 40, rawText = "SECRET_LOG_MARKER", parseStatus = ParseStatus.CONFIRMED),
        )
        db.feedback().insert(Feedback(logId = logId, trackId = trackId, text = "fb", model = "m", promptName = "p", createdAt = 41))
        db.nextSteps().insert(NextStep(trackId = trackId, text = "next", createdAt = 42))
        db.sessions().insert(Session(trackId = trackId, startAt = 43, endAt = 44))
        val dayTypeId = db.dayTypes().insert(DayType(name = "Daily", order = 0, weekdays = listOf(1, 2, 3, 4, 5, 6, 7)))
        db.dayTypes().assign(DayAssignment(LocalDate.of(2026, 12, 20), dayTypeId))
        db.sleep().put(SleepRecord(date = LocalDate.of(2026, 12, 20), bedAt = 45, wakeAt = 46, totalMin = 420, source = SleepSource.MANUAL))
        db.balance().insert(BalanceEvent(occurredAt = 47, kind = BalanceKind.SET, amount = 100))
        db.reviews().upsert(
            Review(
                period = ReviewPeriod.WEEK, start = LocalDate.of(2026, 12, 14), end = LocalDate.of(2026, 12, 20), stats = "{}",
                writtenBy = ReviewSource.AI, whatWorked = "SECRET_REVIEW_MARKER", whatGotInWay = "tired", change = "smaller", submittedAt = 48,
            ),
        )
        db.usage().insert(UsageRecord(at = 49, model = "m", promptName = "p", cacheHitTokens = 1, cacheMissTokens = 2, outputTokens = 3, costCny = 0.1))
        db.reviewQuestions().insert(ReviewQuestion(order = 0, text = "q?"))
        db.commits().insertAll(listOf(GitCommit(sha = "abc", trackId = trackId, repo = "me/r", committedAt = 50, message = "msg")))
        db.proofs().insert(Proof(stepId = unitId, logId = logId, kind = ProofKind.LINE, value = "SECRET_PROOF_VALUE", createdAt = 51))
        db.coach().insert(CoachMessage(role = CoachRole.COACH, kind = CoachKind.SUGGESTION, text = "SECRET_COACH_MARKER", source = ReviewSource.LOCAL, accepted = true, refs = listOf(logId), createdAt = 52))
        db.privateNotes().insert(PrivateNote(text = "SECRET_NOTE_MARKER", createdAt = 53))
    }

    private fun containsBytes(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty()) return true
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return true
        }
        return false
    }

    @Test
    fun `crypto uses strong parameters and a fresh nonce per file`() {
        assertTrue(BackupCrypto.ITERATIONS >= 600_000)
        assertEquals(600_000, BackupCrypto.ITERATIONS)
        val key = BackupCrypto.deriveKey("correct horse battery".toCharArray(), iterations = iterations)
        assertEquals(SALT_BYTES, key.salt.size)
        assertEquals(32, key.key.size)
        val other = BackupCrypto.deriveKey("correct horse battery".toCharArray(), iterations = iterations)
        assertFalse(key.salt.contentEquals(other.salt))

        val a = BackupCrypto.seal("same plaintext".toByteArray(), key)
        val b = BackupCrypto.seal("same plaintext".toByteArray(), key)
        assertArrayEquals("WPB1".toByteArray(), a.copyOfRange(0, 4))
        assertArrayEquals(key.salt, a.copyOfRange(4, 4 + SALT_BYTES))
        assertFalse(a.copyOfRange(20, 32).contentEquals(b.copyOfRange(20, 32)))
        assertFalse(a.contentEquals(b))
        assertEquals("same plaintext", BackupCrypto.open(a, key).decodeToString())
    }

    @Test
    fun `export and import round-trip every v2 table and new review columns`() = runTest {
        seedV2(sourceDb)
        val bytes = BackupFormat.export(sourceDb, now = 100, appVersion = "4.0.0")
        assertTrue(bytes.decodeToString().contains("SECRET_REVIEW_MARKER"))

        targetDb.tracks().insert(Track(domain = Domain.MATH, title = "Old", createdAt = 1, updatedAt = 1))
        val doc = BackupFormat.decode(bytes)
        BackupFormat.import(targetDb, doc)
        assertEquals(doc, BackupFormat.decode(BackupFormat.export(targetDb, now = 100, appVersion = "4.0.0")))

        val review = targetDb.reviews().all().single()
        assertEquals(ReviewSource.AI, review.writtenBy)
        assertEquals("SECRET_REVIEW_MARKER", review.whatWorked)
        assertEquals("tired", review.whatGotInWay)
        assertEquals("smaller", review.change)
        assertEquals("SECRET_PROOF_VALUE", targetDb.proofs().all().single().value)
        assertEquals("SECRET_COACH_MARKER", targetDb.coach().all().single().text)
        assertEquals("SECRET_NOTE_MARKER", targetDb.privateNotes().all().single().text)
        val unit = targetDb.units().all().single()
        assertEquals("SECRET_PROOF_MARKER", unit.proof)
        assertEquals("dinner", unit.after)
        assertEquals("desk", unit.place)
        assertEquals(15, unit.minutes)
        assertEquals(LocalDate.of(2026, 12, 20), unit.scheduledFor)
    }

    @Test
    fun `ciphertext contains no known plaintext`() = runTest {
        seedV2(sourceDb)
        val plain = BackupFormat.export(sourceDb, now = 100, appVersion = "4.0.0")
        assertTrue(plain.decodeToString().contains("SECRET_TITLE_MARKER"))
        val key = BackupCrypto.deriveKey("correct horse battery".toCharArray(), iterations = iterations)
        val sealed = BackupCrypto.seal(plain, key)
        listOf(
            "SECRET_TITLE_MARKER", "SECRET_PROOF_MARKER", "SECRET_LOG_MARKER", "SECRET_REVIEW_MARKER",
            "SECRET_PROOF_VALUE", "SECRET_COACH_MARKER", "SECRET_NOTE_MARKER", "schemaVersion", "tables",
        ).forEach { marker ->
            assertFalse("found $marker in ciphertext", containsBytes(sealed, marker.toByteArray()))
        }
    }

    @Test
    fun `wrong passphrase and tampered file are rejected with local data unchanged`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        sourceDb.tracks().insert(Track(domain = Domain.READING, title = "Remote", createdAt = 10, updatedAt = 10))
        targetDb.tracks().insert(Track(domain = Domain.MATH, title = "Local", createdAt = 20, updatedAt = 20))
        val key = BackupCrypto.deriveKey("correct horse battery".toCharArray(), iterations = iterations)
        val sealed = BackupCrypto.seal(BackupFormat.export(sourceDb, now = 100, appVersion = "4.0.0"), key)
        val file = BackupFile("f1", "waypoint-20261215-090000.wpb", 1_782_000_000_000, sealed.size.toLong())
        val manager = manager(targetDb, settings)

        serve(sealed)
        val wrong = runCatching { manager.prepareRestore("token", file, "wrong passphrase") }.exceptionOrNull()
        assertTrue(wrong is WrongPassphrase)
        assertEquals(listOf("Local"), targetDb.tracks().all().map { it.title })
        assertNull(settings.backupKey())

        val tampered = sealed.copyOf().also { it[it.lastIndex] = (it[it.lastIndex].toInt() xor 0xFF).toByte() }
        serve(tampered)
        val bad = runCatching { manager.prepareRestore("token", file, "correct horse battery") }.exceptionOrNull()
        assertTrue(bad is WrongPassphrase)
        assertEquals(listOf("Local"), targetDb.tracks().all().map { it.title })
        assertNull(settings.backupKey())

        serve("not a waypoint backup".toByteArray())
        val garbage = runCatching { manager.prepareRestore("token", file, "correct horse battery") }.exceptionOrNull()
        assertTrue(garbage is NotABackup)
        assertEquals(listOf("Local"), targetDb.tracks().all().map { it.title })
        assertNull(settings.backupKey())
    }

    @Test
    fun `newer local data is flagged and restore waits for confirmation`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        sourceDb.tracks().insert(Track(domain = Domain.READING, title = "Remote", createdAt = 10, updatedAt = 10))
        targetDb.tracks().insert(Track(domain = Domain.MATH, title = "Local", createdAt = 5_000, updatedAt = 5_000))
        val key = BackupCrypto.deriveKey("correct horse battery".toCharArray(), iterations = iterations)
        val sealed = BackupCrypto.seal(BackupFormat.export(sourceDb, now = 1_000, appVersion = "4.0.0"), key)
        val file = BackupFile("f1", "waypoint-20261215-090000.wpb", 1_782_000_000_000, sealed.size.toLong())
        val manager = manager(targetDb, settings)

        serve(sealed)
        val plan = manager.prepareRestore("token", file, "correct horse battery")
        assertTrue(plan.comparison.localNewer)
        assertEquals(5_000L, plan.comparison.localLatestAt)
        assertEquals(1_000L, plan.comparison.remoteExportedAt)
        assertTrue(plan.comparison.localRows > 0)
        assertTrue(plan.comparison.remoteRows > 0)
        // Nothing changed until the user confirms.
        assertEquals(listOf("Local"), targetDb.tracks().all().map { it.title })
        assertNull(settings.backupKey())

        manager.applyRestore(plan)
        assertEquals(listOf("Remote"), targetDb.tracks().all().map { it.title })
        assertArrayEquals(plan.key.encoded(), settings.backupKey())
    }

    @Test
    fun `failed restore rolls back atomically and leaves local data untouched`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        val trackId = targetDb.tracks().insert(Track(domain = Domain.MATH, title = "KeepMe", createdAt = 10, updatedAt = 10))
        targetDb.units().insert(TrackUnit(trackId = trackId, order = 0, title = "Keep step"))
        targetDb.logs().insert(LogEntry(trackId = trackId, occurredAt = 20, createdAt = 20, rawText = "keep"))

        val badDoc = BackupDocument(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            exportedAt = 100,
            appVersion = "4.0.0",
            tables = Tables(
                tracks = listOf(Track(id = 50, domain = Domain.READING, title = "Replacement", createdAt = 1, updatedAt = 1)),
                proofs = listOf(Proof(stepId = 9999, kind = ProofKind.LINE, value = "orphan proof", createdAt = 1)),
            ),
        )
        val key = BackupCrypto.deriveKey("correct horse battery".toCharArray(), iterations = iterations)
        val plan = RestorePlan(
            file = BackupFile("f1", "waypoint-20261215-090000.wpb", 1_782_000_000_000, 1),
            document = badDoc,
            key = key,
            comparison = RestoreComparison(100, 2, 3, 20, false),
        )
        val failure = runCatching { manager(targetDb, settings).applyRestore(plan) }.exceptionOrNull()
        assertNotNull(failure)
        assertEquals(listOf("KeepMe"), targetDb.tracks().all().map { it.title })
        assertEquals(1, targetDb.units().all().size)
        assertEquals(listOf("keep"), targetDb.logs().all().map { it.rawText })
        assertNull(settings.backupKey())
    }

    @Test
    fun `backup uploads ciphertext and deletes backups outside retention`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        sourceDb.tracks().insert(Track(domain = Domain.READING, title = "SECRET_UPLOAD_MARKER", createdAt = 10, updatedAt = 10))
        val manager = manager(sourceDb, settings)
        manager.setPassphrase("correct horse battery")
        assertNotNull(settings.backupKey())

        val months = (1..12).map { month ->
            val m = month.toString().padStart(2, '0')
            """{"id":"m$m","name":"waypoint-2026-$m-01-120000.wpb","size":"10","createdTime":"2026-$m-01T12:00:00.000Z"}"""
        }.joinToString(",")
        val list = """{"files":[
            {"id":"new","name":"waypoint-20261215-090000.wpb","size":"100","createdTime":"2026-12-15T09:00:00.000Z"},
            $months,
            {"id":"old","name":"waypoint-old.wpb","size":"10","createdTime":"2019-01-01T00:00:00.000Z"}
        ]}"""
        server.enqueue(MockResponse().setBody("""{"id":"new"}"""))
        server.enqueue(MockResponse().setBody(list))
        server.enqueue(MockResponse().setResponseCode(204))

        manager.backup("token")
        val upload = server.takeRequest()
        assertEquals("POST", upload.method)
        assertEquals("/upload/drive/v3/files?uploadType=multipart&fields=id", upload.path)
        assertEquals("Bearer token", upload.getHeader("Authorization"))
        val body = upload.body.readByteArray()
        assertTrue(containsBytes(body, "WPB1".toByteArray()))
        assertTrue(String(body, Charsets.ISO_8859_1).contains("waypoint-20261215-090000.wpb"))
        assertFalse(containsBytes(body, "SECRET_UPLOAD_MARKER".toByteArray()))

        val listRequest = server.takeRequest()
        assertEquals("GET", listRequest.method)
        val delete = server.takeRequest()
        assertEquals("DELETE", delete.method)
        assertEquals("/drive/v3/files/old", delete.path)
        assertEquals(3, server.requestCount)

        val state = settings.current().backup
        assertEquals(clock.now(), state.lastSuccessAt)
        assertNull(state.lastError)
        assertFalse(state.needsAuthorization)
    }

    @Test
    fun `unauthorized backup marks authorization needed`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        sourceDb.tracks().insert(Track(domain = Domain.READING, title = "Book", createdAt = 10, updatedAt = 10))
        val manager = manager(sourceDb, settings)
        manager.setPassphrase("correct horse battery")
        server.enqueue(MockResponse().setResponseCode(401))

        val failure = runCatching { manager.backup("expired") }.exceptionOrNull()
        assertTrue(failure is DriveException && failure.unauthorized)
        val state = settings.current().backup
        assertTrue(state.needsAuthorization)
        assertEquals("Drive HTTP 401", state.lastError)
        assertEquals(1, server.requestCount)
    }
}
