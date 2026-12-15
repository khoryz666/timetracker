package com.khoryz666.waypoint.ingest

import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.BalanceEvent
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.Session
import com.khoryz666.waypoint.data.SleepRecord
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.domain.AppClock
import com.khoryz666.waypoint.domain.BalanceKind
import com.khoryz666.waypoint.domain.Domain
import com.khoryz666.waypoint.domain.EntryDraft
import com.khoryz666.waypoint.domain.EntryRules
import com.khoryz666.waypoint.domain.EntryType
import com.khoryz666.waypoint.domain.LogKind
import com.khoryz666.waypoint.domain.ParseStatus
import com.khoryz666.waypoint.domain.Structured
import com.khoryz666.waypoint.domain.MINUTE_MS
import com.khoryz666.waypoint.domain.SleepSource
import com.khoryz666.waypoint.domain.TrackStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

/** A confirmed local entry saved to Room, kept as the handle for Undo. */
sealed interface SavedLocalEntry {
    val type: EntryType
    val attachmentLogId: Long? get() = null

    data class Spending(val id: Long, override val attachmentLogId: Long? = null) : SavedLocalEntry {
        override val type = EntryType.SPENDING
    }

    data class Sleep(val id: Long, val previous: SleepRecord? = null, override val attachmentLogId: Long? = null) : SavedLocalEntry {
        override val type = EntryType.SLEEP
    }

    data class Focus(val sessionId: Long, override val attachmentLogId: Long? = null) : SavedLocalEntry {
        override val type = EntryType.FOCUS
    }

    data class Goal(val trackId: Long, override val attachmentLogId: Long? = null) : SavedLocalEntry {
        override val type = EntryType.GOAL
    }
}

/**
 * Saves the four local entry types straight to Room without any network or key (rules 1, 2).
 * Every save returns a [SavedLocalEntry] handle so Undo removes exactly what was written.
 */
class LocalEntries(private val db: AppDatabase, private val clock: AppClock) {

    suspend fun save(draft: EntryDraft, imagePaths: List<String> = emptyList()): SavedLocalEntry {
        val saved = when (draft.type) {
            EntryType.SPENDING -> saveSpending(draft)
            EntryType.SLEEP -> saveSleep(draft)
            EntryType.FOCUS -> saveFocus(draft)
            EntryType.GOAL -> saveGoal(draft)
        }
        if (imagePaths.isEmpty()) return saved
        val now = clock.now()
        val logId = db.logs().insert(
            LogEntry(
                trackId = (saved as? SavedLocalEntry.Focus)?.let { null },
                kind = LogKind.REPORT,
                occurredAt = now,
                createdAt = now,
                rawText = draft.raw,
                rawImageUris = imagePaths,
                structured = Structured.Note(draft.raw),
                parseStatus = ParseStatus.CONFIRMED,
            ),
        )
        return when (saved) {
            is SavedLocalEntry.Spending -> saved.copy(attachmentLogId = logId)
            is SavedLocalEntry.Sleep -> saved.copy(attachmentLogId = logId)
            is SavedLocalEntry.Focus -> saved.copy(attachmentLogId = logId)
            is SavedLocalEntry.Goal -> saved.copy(attachmentLogId = logId)
        }
    }

    suspend fun undo(saved: SavedLocalEntry) {
        saved.attachmentLogId?.let { logId ->
            db.logs().get(logId)?.rawImageUris?.forEach { path -> runCatching { java.io.File(path).delete() } }
            db.logs().delete(logId)
        }
        when (saved) {
            is SavedLocalEntry.Spending -> db.balance().softDelete(saved.id, clock.now())
            is SavedLocalEntry.Sleep -> {
                db.sleep().delete(saved.id)
                saved.previous?.let { db.sleep().put(it) }
            }
            is SavedLocalEntry.Focus -> db.sessions().deleteFinished(saved.sessionId)
            is SavedLocalEntry.Goal -> withContext(Dispatchers.IO) {
                db.openHelper.writableDatabase.execSQL("DELETE FROM tracks WHERE id = ?", arrayOf<Any?>(saved.trackId))
            }
        }
    }

    private suspend fun saveSpending(draft: EntryDraft): SavedLocalEntry.Spending {
        val amount = draft.amountMinor ?: throw IllegalArgumentException("amount required")
        require(amount in EntryRules.SPENDING_MINOR) { "amount out of range" }
        val date = draft.date ?: clock.today()
        val occurredAt = clock.at(date, LocalTime.NOON)
        val id = db.balance().insert(
            BalanceEvent(
                occurredAt = occurredAt,
                kind = BalanceKind.DELTA,
                amount = -amount,
                note = draft.note?.trim()?.ifEmpty { null },
            ),
        )
        return SavedLocalEntry.Spending(id)
    }

    private suspend fun saveSleep(draft: EntryDraft): SavedLocalEntry.Sleep {
        val date = draft.date ?: clock.today()
        val fromTimes = if (!draft.bed.isNullOrBlank() && !draft.wake.isNullOrBlank()) sleepMinutes(draft.bed, draft.wake) else null
        val total = fromTimes ?: draft.minutes ?: throw IllegalArgumentException("sleep minutes required")
        require(total in EntryRules.SLEEP_MINUTES) { "sleep minutes out of range" }
        val record = buildSleepRecord(date, draft.bed, draft.wake, total, clock)
        val previous = db.sleep().onDates(listOf(date)).firstOrNull()
        val id = db.sleep().put(record)
        return SavedLocalEntry.Sleep(id, previous)
    }

    private suspend fun saveFocus(draft: EntryDraft): SavedLocalEntry.Focus {
        val minutes = draft.minutes ?: throw IllegalArgumentException("minutes required")
        require(minutes in EntryRules.FOCUS_MINUTES) { "minutes out of range" }
        val title = draft.title?.trim().orEmpty()
        require(title.isNotEmpty()) { "goal title required" }
        val now = clock.now()
        val date = draft.date ?: clock.today()
        val end = if (date == clock.today()) now else clock.at(date, clock.timeOf(now))
        val trackId = db.tracks().active().firstOrNull { it.title.trim().equals(title, ignoreCase = true) }?.id
        val id = db.sessions().insert(
            Session(trackId = trackId, startAt = end - minutes * MINUTE_MS, endAt = end, note = draft.note?.trim()?.ifEmpty { null }),
        )
        return SavedLocalEntry.Focus(id)
    }

    private suspend fun saveGoal(draft: EntryDraft): SavedLocalEntry.Goal {
        val title = draft.title?.trim().orEmpty()
        require(title.length in EntryRules.GOAL_TITLE_LENGTH) { "goal title required" }
        val now = clock.now()
        val id = db.tracks().insert(
            Track(
                domain = Domain.PROJECT,
                title = title,
                status = TrackStatus.ACTIVE,
                goal = "",
                createdAt = now,
                updatedAt = now,
            ),
        )
        return SavedLocalEntry.Goal(id)
    }

    companion object {
        /** "23:00" or "9:05" as a time; null when it doesn't read. */
        fun parseTime(text: String?): LocalTime? =
            text?.trim()?.takeIf { it.isNotEmpty() }?.let { runCatching { LocalTime.parse(it) }.getOrNull() ?: parseHourMinute(it) }

        private fun parseHourMinute(text: String): LocalTime? {
            val parts = text.split(':')
            if (parts.size != 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return LocalTime.of(h, m)
        }

        /** Bed-to-wake length in minutes, wrapping at midnight, like the parser. */
        fun sleepMinutes(bed: String, wake: String): Int? {
            val bedT = parseTime(bed) ?: return null
            val wakeT = parseTime(wake) ?: return null
            val bedMin = bedT.hour * 60 + bedT.minute
            val wakeMin = wakeT.hour * 60 + wakeT.minute
            return ((wakeMin - bedMin) % 1440 + 1440) % 1440
        }

        /**
         * A manual night record: bed/wake become instants in [clock]'s zone, with a bedtime from
         * noon onwards belonging to the evening before [date]. Without bed/wake, wake is 07:00
         * on [date] and bed is [totalMin] before it.
         */
        fun buildSleepRecord(date: LocalDate, bed: String?, wake: String?, totalMin: Int, clock: AppClock, id: Long = 0): SleepRecord {
            val zone = clock.zone()
            val bedT = parseTime(bed)
            val wakeT = parseTime(wake)
            var bedAt: Long? = null
            var wakeAt: Long? = null
            if (bedT != null && wakeT != null) {
                val bedDate = if (bedT.hour >= 12) date.minusDays(1) else date
                bedAt = bedDate.atTime(bedT).atZone(zone).toInstant().toEpochMilli()
                wakeAt = date.atTime(wakeT).atZone(zone).toInstant().toEpochMilli()
            } else {
                val end = date.atTime(LocalTime.of(7, 0)).atZone(zone).toInstant().toEpochMilli()
                wakeAt = end
                bedAt = end - totalMin * MINUTE_MS
            }
            return SleepRecord(id = id, date = date, bedAt = bedAt, wakeAt = wakeAt, totalMin = totalMin, source = SleepSource.MANUAL)
        }
    }
}
