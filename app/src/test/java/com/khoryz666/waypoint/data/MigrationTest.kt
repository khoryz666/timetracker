package com.khoryz666.waypoint.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Every exported schema version opens and migrates to the current one with a schema identical
 * to the entities (spec 10.3). Add a case per new version; the loop covers the chain.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    private val current = 2

    @Test
    fun `every version from 1 migrates to the current schema`() {
        for (from in 1..current) {
            val name = "migration-$from.db"
            helper.createDatabase(name, from).use { db ->
                db.execSQL("INSERT INTO tracks (id, domain, title, status, initialState, goal, goalCriteria, planNotes, rollingSummary, logsSinceSummary, githubRepos, createdAt, updatedAt) VALUES (1, 'READING', 'A book', 'ACTIVE', '', 'Finish it', '[]', '', '', 0, '[]', 1, 1)")
                db.execSQL("INSERT INTO units (id, trackId, `order`, title, status, reviewStep) VALUES (1, 1, 0, 'First step', 'TODO', 0)")
                db.execSQL("INSERT INTO logs (trackId, kind, occurredAt, createdAt, rawText, rawImageUris, unitIds, parseStatus) VALUES (1, 'REPORT', 2, 2, 'Read chapter one', '[]', '[]', 'CONFIRMED')")
                db.execSQL("INSERT INTO sleep_records (date, totalMin, source) VALUES ('2026-12-15', 450, 'MANUAL')")
                db.execSQL("INSERT INTO balance_events (occurredAt, kind, amount, note) VALUES (3, 'DELTA', -950, 'lunch')")
                db.execSQL("INSERT INTO reviews (period, start, end, stats, answers, narrative, oneThingToFix, top3) VALUES ('WEEK', '2026-12-14', '2026-12-20', '{}', '{}', 'old review', '', '[]')")
            }
            helper.runMigrationsAndValidate(name, current, true, *AppDatabase.MIGRATIONS).use { db ->
                db.query("SELECT title FROM tracks WHERE id = 1").use { cursor ->
                    cursor.moveToFirst()
                    assertEquals("A book", cursor.getString(0))
                }
                db.query("SELECT title, proof, `after`, place, minutes, scheduledFor FROM units WHERE id = 1").use { cursor ->
                    cursor.moveToFirst()
                    assertEquals("First step", cursor.getString(0))
                    assertEquals("", cursor.getString(1))
                    assertEquals("", cursor.getString(2))
                    assertEquals("", cursor.getString(3))
                    assertEquals(null, cursor.getString(4))
                    assertEquals(null, cursor.getString(5))
                }
                db.query("SELECT rawText FROM logs WHERE trackId = 1").use { cursor ->
                    cursor.moveToFirst()
                    assertEquals("Read chapter one", cursor.getString(0))
                }
                db.query("SELECT totalMin FROM sleep_records").use { cursor ->
                    cursor.moveToFirst()
                    assertEquals(450, cursor.getInt(0))
                }
                db.query("SELECT amount, note FROM balance_events").use { cursor ->
                    cursor.moveToFirst()
                    assertEquals(-950L, cursor.getLong(0))
                    assertEquals("lunch", cursor.getString(1))
                }
                db.query("SELECT narrative, writtenBy, whatWorked, whatGotInWay, `change` FROM reviews").use { cursor ->
                    cursor.moveToFirst()
                    assertEquals("old review", cursor.getString(0))
                    assertEquals("LOCAL", cursor.getString(1))
                    assertEquals("", cursor.getString(2))
                    assertEquals("", cursor.getString(3))
                    assertEquals("", cursor.getString(4))
                }
                db.query("SELECT COUNT(*) FROM proofs").use { cursor ->
                    cursor.moveToFirst()
                    assertEquals(0, cursor.getInt(0))
                }
            }
        }
    }
}
