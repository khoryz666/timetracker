package com.khoryz666.waypoint.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** One visible piece of a day. [timed] is false for Self that nobody chose. */
data class Block(
    val kind: Kind,
    val label: String?,
    val start: Long,
    val end: Long,
    val timed: Boolean,
    val running: Boolean,
) {
    val length: Long get() = end - start
    val title: String get() = label ?: kind.title
}

typealias Totals = Map<Kind, Long>

/** The shortest sleep that can close a day. Anything less is a nap. */
const val NIGHT = 3 * HOUR

/**
 * A day runs from waking up to the next waking up. So the sleep that closes Thursday belongs to
 * Thursday, whether it began at 10 pm or at 3 am. A day is named after the date it began on.
 */
class Days(val log: Log, val zone: ZoneId, val now: Long) {
    private val nights = HashMap<LocalDate, Session>()
    private val over4am = HashMap<LocalDate, Session>()

    init {
        for (s in log.sessions) {
            if (s.kind != Kind.SLEEP) continue
            val end = s.end ?: now
            if (s.end != null && end - s.start >= NIGHT) {
                val d = dateOf(end)
                val known = nights[d]
                if (known == null || end - s.start > known.end!! - known.start) nights[d] = s
            }
            var d = dateOf(s.start)
            while (at(d, 4 * 60) <= end) {
                if (at(d, 4 * 60) >= s.start) over4am[d] = s
                d = d.plusDays(1)
            }
        }
    }

    fun dateOf(t: Long): LocalDate = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()

    fun at(date: LocalDate, minute: Int): Long =
        date.atTime(minute / 60, minute % 60).atZone(zone).toInstant().toEpochMilli()

    /** The sleep whose end began [date]. */
    fun nightBefore(date: LocalDate): Session? = nights[date]

    /** When [date] began, or null while the night before it still runs. With no sleep on record, 4 am. */
    fun wake(date: LocalDate): Long? {
        nights[date]?.let { return it.end }
        val over = over4am[date] ?: return at(date, 4 * 60)
        return over.end
    }

    fun dayOf(t: Long): LocalDate {
        val d = dateOf(t)
        val w = wake(d)
        return if (w == null || t < w) d.minusDays(1) else d
    }

    val today: LocalDate = dayOf(now)

    fun start(date: LocalDate): Long = wake(date) ?: now

    /** The end of [date], or now when it is not over. */
    fun end(date: LocalDate): Long = minOf(wake(date.plusDays(1)) ?: now, now).coerceAtLeast(start(date))

    private fun firstEndingAfter(t: Long): Int {
        var lo = 0
        var hi = log.sessions.size
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (log.sessions[mid].until <= t) lo = mid + 1 else hi = mid
        }
        return lo
    }

    private fun firstScrollAfter(t: Long): Int {
        var lo = 0
        var hi = log.scrolls.size
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (log.scrolls[mid].end <= t) lo = mid + 1 else hi = mid
        }
        return lo
    }

    fun blocks(date: LocalDate): List<Block> = blocks(start(date), end(date))

    /** Every minute of the stretch, once: sessions, then untimed Self in the gaps, then scrolling on top. */
    fun blocks(from: Long, to: Long): List<Block> {
        if (to <= from) return emptyList()
        val base = ArrayList<Block>()
        var t = from
        var i = firstEndingAfter(from)
        while (i < log.sessions.size && log.sessions[i].start < to) {
            val s = log.sessions[i++]
            val a = maxOf(s.start, from)
            val b = minOf(s.end ?: now, to)
            if (b <= a) continue
            if (a > t) base += Block(Kind.SELF, null, t, a, timed = false, running = false)
            base += Block(s.kind, s.label, a, b, timed = true, running = s.end == null)
            t = b
        }
        if (t < to) base += Block(Kind.SELF, null, t, to, timed = false, running = false)

        val out = ArrayList<Block>()
        var j = firstScrollAfter(from)
        for (b in base) {
            var at = b.start
            while (j < log.scrolls.size && log.scrolls[j].start < b.end) {
                val s = log.scrolls[j]
                val a = maxOf(s.start, at)
                val e = minOf(s.end, b.end)
                if (e > a) {
                    if (a > at) out += b.copy(start = at, end = a, running = false)
                    val last = out.lastOrNull()
                    if (last != null && last.kind == Kind.SCROLL && last.end == a) {
                        out[out.size - 1] = last.copy(end = e)
                    } else {
                        out += Block(Kind.SCROLL, null, a, e, timed = true, running = false)
                    }
                    at = e
                }
                if (s.end > b.end) break
                j++
            }
            if (at < b.end) out += b.copy(start = at)
        }
        return out
    }

    fun totals(from: Long, to: Long): Totals =
        blocks(from, to).groupingBy { it.kind }.fold(0L) { sum, b -> sum + b.length }

    fun totals(date: LocalDate): Totals = totals(start(date), end(date))
}

fun List<Totals>.sum(): Totals = Kind.entries.associateWith { k -> sumOf { it[k] ?: 0L } }
fun Totals.of(kind: Kind): Long = this[kind] ?: 0L
fun daysBetween(a: LocalDate, b: LocalDate): Int = ChronoUnit.DAYS.between(a, b).toInt()
