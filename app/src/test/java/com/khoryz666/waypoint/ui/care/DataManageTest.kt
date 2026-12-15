package com.khoryz666.waypoint.ui.care

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.PrivateNote
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.Domain
import com.khoryz666.waypoint.domain.FixedClock
import com.khoryz666.waypoint.domain.TrackStatus
import com.khoryz666.waypoint.fakes.testSettings
import kotlinx.coroutines.test.runTest
import org.junit.After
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
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class DataManageTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 15, 9, 0))
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()

    @After fun tearDown() = db.close()

    private suspend fun seed() {
        val trackId = db.tracks().insert(
            Track(domain = Domain.PROJECT, title = "Publish game", status = TrackStatus.ACTIVE, createdAt = clock.now(), updatedAt = clock.now()),
        )
        db.units().insert(TrackUnit(trackId = trackId, order = 0, title = "Install the engine"))
        db.logs().insert(LogEntry(occurredAt = clock.now(), createdAt = clock.now(), rawText = "ran 2 km"))
        db.privateNotes().insert(PrivateNote(text = "secret note", createdAt = clock.now()))
    }

    @Test
    fun `privacy copy has rule 9 wording and truthful AI wording`() {
        assertEquals(
            "Data is stored on your phone. Only what you send to the AI, and encrypted backups you turn on, leave it.",
            context.getString(com.khoryz666.waypoint.R.string.k_privacy_rule9),
        )
        val ai = context.getString(com.khoryz666.waypoint.R.string.k_privacy_deepseek_body)
        assertTrue(ai.contains("Never photos or your full log."))
        assertFalse(ai.contains("Photos only when you attach them"))
    }

    @Test
    fun `export writes JSON with local rows and shares via FileProvider`() = runTest {
        seed()
        val file = LocalData.export(context, db, clock, "4.0.0")
        assertTrue(file.exists())
        val text = file.readText()
        assertTrue(text.contains("Publish game"))
        assertTrue(text.contains("Install the engine"))
        assertTrue(text.contains("ran 2 km"))
        assertTrue(text.contains("secret note"))

        val share = LocalData.shareIntent(context, file)
        assertEquals(Intent.ACTION_SEND, share.action)
        assertEquals("application/json", share.type)
        val stream = IntentCompat.getParcelableExtra(share, Intent.EXTRA_STREAM, Uri::class.java)
        assertNotNull(stream)
        assertTrue(share.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun `delete everything clears tables keys and onboarding`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        seed()
        settings.setApiKey("sk-secret")
        settings.setGithubToken("gh-secret", "me")
        settings.setBackupKey(byteArrayOf(1, 2, 3))
        settings.update {
            it.copy(
                onboarded = true,
                aiEnabled = true,
                aiAgeConfirmed = true,
                trustedContactName = "Aina",
                trustedContactNumber = "+60123456789",
            )
        }
        assertTrue(settings.current().onboarded)

        LocalData.deleteEverything(context, db, settings)

        assertTrue(db.tracks().all().isEmpty())
        assertTrue(db.units().all().isEmpty())
        assertTrue(db.logs().all().isEmpty())
        assertTrue(db.privateNotes().all().isEmpty())
        assertTrue(db.coach().all().isEmpty())
        assertTrue(db.sleep().all().isEmpty())
        assertTrue(db.balance().all().isEmpty())
        assertTrue(db.reviews().all().isEmpty())
        assertTrue(db.proofs().all().isEmpty())

        val s = settings.current()
        assertFalse(s.onboarded)
        assertFalse(s.aiEnabled)
        assertFalse(s.aiAgeConfirmed)
        assertFalse(s.hasApiKey)
        assertFalse(s.hasGithubToken)
        assertFalse(s.backup.hasKey)
        assertNull(s.trustedContactName)
        assertNull(s.trustedContactNumber)
        assertNull(settings.apiKey())
        assertNull(settings.githubToken())
        assertNull(settings.backupKey())
    }
}
