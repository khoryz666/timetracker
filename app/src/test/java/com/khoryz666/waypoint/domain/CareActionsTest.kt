package com.khoryz666.waypoint.domain

import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.fakes.testSettings
import com.khoryz666.waypoint.ui.care.CareContacts
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class CareActionsTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = FixedClock(LocalDateTime.of(2026, 12, 15, 9, 0))
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val server = MockWebServer().apply { start() }

    @After fun tearDown() {
        db.close()
        server.shutdown()
    }

    private suspend fun activeStep(): TrackUnit {
        val trackId = db.tracks().insert(
            Track(domain = Domain.PROJECT, title = "Publish game", status = TrackStatus.ACTIVE, createdAt = clock.now(), updatedAt = clock.now()),
        )
        val id = db.units().insert(
            TrackUnit(trackId = trackId, order = 0, title = "Draw", scheduledFor = clock.today()),
        )
        return db.units().get(id)!!
    }

    @Test
    fun `keep writing saves a private note locally and sends nothing`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        val repo = CareRepository(db, settings, clock)
        val id = repo.savePrivateNote("  everything feels heavy  ")
        assertTrue(id > 0)
        val notes = db.privateNotes().all()
        assertEquals(1, notes.size)
        assertEquals("everything feels heavy", notes.single().text)
        assertEquals(clock.now(), notes.single().createdAt)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `rest today moves the current step to tomorrow with no penalty`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        val repo = CareRepository(db, settings, clock)
        val step = activeStep()

        val moved = repo.restToday()
        assertEquals(step.id, moved)
        val after = db.units().get(step.id)!!
        assertEquals(LocalDate.of(2026, 12, 16), after.scheduledFor)
        assertEquals(UnitStatus.TODO, after.status)
        assertNull(after.doneAt)
        assertNull(after.nextReviewAt)
        assertEquals(step.order, after.order)
        assertFalse(db.privateNotes().all().isNotEmpty())
    }

    @Test
    fun `trusted contact is stored and message intent has no body`() = runTest {
        val settings = testSettings(backgroundScope, tmp.root)
        val repo = CareRepository(db, settings, clock)
        repo.saveTrustedContact("Aina", "+60123456789")
        assertEquals("Aina", settings.current().trustedContactName)
        assertEquals("+60123456789", settings.current().trustedContactNumber)

        val sms = CareContacts.smsIntent("+60123 456 789")
        assertEquals(Intent.ACTION_SENDTO, sms.action)
        assertEquals("smsto:+60123456789", sms.dataString)
        assertNull(sms.getStringExtra(Intent.EXTRA_TEXT))
        assertNull(sms.getStringExtra("sms_body"))
        assertTrue(sms.clipData == null)

        val dial = CareContacts.dialIntent("03-7627 2929")
        assertEquals(Intent.ACTION_DIAL, dial.action)
        assertEquals("tel:0376272929", dial.dataString)

        val pick = CareContacts.pickContactIntent()
        assertEquals(Intent.ACTION_PICK, pick.action)
        assertEquals(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, pick.data)
    }
}
