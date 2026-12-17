package com.khoryz666.waypoint.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/** What the person can set. Zero turns a reminder off. */
data class Prefs(
    val nudge: Int = 10,
    val bed: Int = 23 * 60,
    val long: Int = 90,
)

/** What was already said, so nothing is said twice. */
data class Said(
    /** Start of the scrolling stretch that got its first nudge. */
    val scroll: Long = 0,
    val quietUntil: Long = 0,
    /** Start of the work session that got its long work reminder. */
    val long: Long = 0,
    /** The day that got its bedtime reminder. */
    val bed: Long = 0,
    /** The Monday of the week that got its summary. */
    val week: Long = 0,
    /** The end of the last night that was guessed, so a deleted guess stays deleted. */
    val night: Long = 0,
)

enum class Notice { TINY, LONG, BED, WEEK, SCROLL, SCROLL_AGAIN, SCROLL_BED }

/** Decides when to speak up. It looks only at what it is given, so every rule can be tested. */
class Notices(private val days: Days, private val prefs: Prefs, private val said: Said, private val tinyEnd: Long?) {
    private val now = days.now
    private val run = days.log.running
    private val local = Instant.ofEpochMilli(now).atZone(days.zone)

    /** The bedtime of the day that is running. An early hour such as 1:00 means after midnight. */
    private val bedtime: Long = days.at(if (prefs.bed < 12 * 60) days.today.plusDays(1) else days.today, prefs.bed)
    private val week: LocalDate = Stats(days).monday(days.today)
    private val weekEnds: Long = days.at(week.plusDays(6), 20 * 60)

    /** [scrollingSince] is when the current stretch in a scrolling app began, or null. */
    fun due(scrollingSince: Long?): Pair<Notice, Said>? {
        if (tinyEnd != null && now >= tinyEnd) return Notice.TINY to said
        val today = days.today.toEpochDay()
        val late = now >= bedtime - 30 * MINUTE

        if (scrollingSince != null && prefs.nudge > 0 && now >= said.quietUntil && run?.kind != Kind.SLEEP) {
            val length = now - scrollingSince
            val first = prefs.nudge * MINUTE
            if (late && length >= first) return Notice.SCROLL_BED to said.copy(scroll = scrollingSince, quietUntil = now + HOUR)
            if (said.scroll != scrollingSince && length >= first) return Notice.SCROLL to said.copy(scroll = scrollingSince)
            if (said.scroll == scrollingSince && length >= 3 * first) return Notice.SCROLL_AGAIN to said.copy(quietUntil = now + 2 * HOUR)
        }
        if (run?.kind == Kind.WORK) {
            if (now >= bedtime && said.bed != today) return Notice.BED to said.copy(bed = today)
            if (prefs.long > 0 && said.long != run.start && now - run.start >= prefs.long * MINUTE) {
                return Notice.LONG to said.copy(long = run.start)
            }
        }
        if (local.dayOfWeek == DayOfWeek.SUNDAY && now >= weekEnds && said.week != week.toEpochDay() && run?.kind != Kind.SLEEP) {
            return Notice.WEEK to said.copy(week = week.toEpochDay())
        }
        return null
    }

    /** The next moment worth waking up for, even with the screen off. */
    fun next(): Long? = listOfNotNull(
        tinyEnd,
        bedtime.takeIf { run?.kind == Kind.WORK },
        (run?.start ?: 0).plus(prefs.long * MINUTE).takeIf { run?.kind == Kind.WORK && prefs.long > 0 },
        weekEnds,
    ).filter { it > now }.minOrNull()
}
