package com.khoryz666.waypoint.ui.coach

import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.domain.AppClock
import com.khoryz666.waypoint.domain.RoomSummary
import com.khoryz666.waypoint.domain.WeekSummaryInput
import com.khoryz666.waypoint.domain.buildWeekSummary
import com.khoryz666.waypoint.domain.weekRange
import java.time.LocalDate

/** Calculates a Room week summary for a date range in Kotlin before any AI or UI copy (rule 7). */
class WeekSummaryRepository(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val clock: AppClock,
) {
    /** The seven days starting at [start] (normally the profile's week start). */
    suspend fun summaryFor(start: LocalDate): RoomSummary {
        val until = start.plusDays(7)
        val range = clock.bounds(start, until)
        val input = WeekSummaryInput(
            from = start,
            until = until,
            tracks = db.tracks().all(),
            units = db.units().all(),
            logs = db.logs().confirmedIn(range.start, range.end),
            sessions = db.sessions().endingIn(range.start, range.end),
            sleep = db.sleep().between(start, until),
            balance = db.balance().live(),
            now = clock.now(),
        )
        val summary = buildWeekSummary(input, clock)
        if (summary.entries > 0) return summary
        // New local entry types live in sessions, sleep_records and balance_events rather than
        // logs; count those Room rows as evidence so Coach and Review do not say "too little".
        val evidence = buildList {
            input.sessions.forEach { add(it.id) }
            input.sleep.forEach { add(it.id) }
            input.balance.filter { it.deletedAt == null && it.occurredAt >= range.start && it.occurredAt < range.end }.forEach { add(it.id) }
        }
        return if (evidence.isEmpty()) summary else summary.copy(entries = evidence.size, logIds = evidence)
    }

    /** The current week for the profile's week start. */
    suspend fun currentWeek(): RoomSummary {
        val start = currentWeekStart()
        return summaryFor(start)
    }

    suspend fun currentWeekStart(): LocalDate {
        val (start, _) = weekRange(clock.today(), settings.current().profile.weekStart)
        return start
    }
}
