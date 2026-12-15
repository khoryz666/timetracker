package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.data.Nudges
import com.khoryz666.waypoint.data.TrackUnit
import java.time.LocalDate
import java.time.LocalTime

/** Pure rules for the evening check-in (11-Pause), kept out of WorkManager for tests. */
object CheckInPolicy {
    /**
     * Today's open step, or null when there is nothing to ask about. A step scheduled for today
     * that is already DONE stays silent even when later steps exist.
     */
    fun openTodayStep(
        units: List<TrackUnit>,
        today: LocalDate,
        dateOf: (Long) -> LocalDate,
    ): TrackUnit? {
        val ordered = units.sortedBy { it.order }
        val scheduledToday = ordered.filter { it.scheduledFor == today }
        if (scheduledToday.isNotEmpty()) return scheduledToday.firstOrNull { !isStepDone(it) }
        if (ordered.any { isStepDone(it) && it.doneAt?.let(dateOf) == today }) return null
        return ordered.firstOrNull { !isStepDone(it) && (it.scheduledFor == null || it.scheduledFor.isBefore(today)) }
    }

    /** Next instant to run the check-in, at most once a day; the same time tomorrow once fired. */
    fun nextCheckInAt(
        time: LocalTime,
        now: Long,
        clock: AppClock,
        lastCheckInDate: LocalDate? = null,
    ): Long {
        val today = clock.today()
        val todayAt = clock.at(today, time)
        return if (lastCheckInDate == today || todayAt <= now) {
            clock.at(today.plusDays(1), time)
        } else {
            todayAt
        }
    }

    data class Gate(val nudges: Nudges, val lastCheckInDate: LocalDate?, val today: LocalDate, val now: Long, val clock: AppClock) {
        fun shouldRunFor(units: List<TrackUnit>): TrackUnit? =
            if (!NudgePolicy.checkInEnabled(nudges) || lastCheckInDate == today) {
                null
            } else {
                openTodayStep(units, today, clock::dateOf)
            }
    }
}
