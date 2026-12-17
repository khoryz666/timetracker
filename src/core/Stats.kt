package com.khoryz666.waypoint.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class Span(val title: String) { WEEK("Week"), MONTH("Month"), YEAR("Year") }

/** What the Past screen shows for one week, month or year. */
class Period(
    val span: Span,
    val first: LocalDate,
    val last: LocalDate,
    val days: List<Pair<LocalDate, Totals>>,
    val total: Totals,
    /** Work against the week before, up to the same point. Weeks only. */
    val ahead: Long?,
    val labels: List<Pair<String, Long>>,
    /** The two hours of the day with the most work, when there is enough to tell. */
    val bestHour: Int?,
)

class Stats(private val days: Days) {
    private val log = days.log

    /** The first day with anything on record. */
    val began: LocalDate = listOfNotNull(
        log.sessions.firstOrNull()?.let { days.dateOf(it.end ?: it.start) },
        log.scrolls.firstOrNull()?.let { days.dateOf(it.start) },
    ).minOrNull() ?: days.today

    fun monday(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun first(span: Span, back: Int): LocalDate = when (span) {
        Span.WEEK -> monday(days.today).minusWeeks(back.toLong())
        Span.MONTH -> days.today.withDayOfMonth(1).minusMonths(back.toLong())
        Span.YEAR -> days.today.withDayOfYear(1).minusYears(back.toLong())
    }

    fun period(span: Span, back: Int): Period {
        val first = first(span, back)
        val last = when (span) {
            Span.WEEK -> first.plusDays(6)
            Span.MONTH -> first.plusMonths(1).minusDays(1)
            Span.YEAR -> first.plusYears(1).minusDays(1)
        }
        val list = dates(first, last).map { it to days.totals(it) }
        val labels = HashMap<String, Long>()
        val hours = LongArray(24)
        for ((d, _) in list) for (b in days.blocks(d)) if (b.kind == Kind.WORK) {
            labels.merge(b.label ?: "No label", b.length, Long::plus)
            var t = b.start
            while (t < b.end) {
                val z = Instant.ofEpochMilli(t).atZone(days.zone)
                val next = minOf(b.end, z.plusHours(1).withMinute(0).withSecond(0).withNano(0).toInstant().toEpochMilli())
                hours[z.hour] += next - t
                t = next
            }
        }
        val total = list.map { it.second }.sum()
        return Period(
            span, first, last, list, total,
            ahead = if (span == Span.WEEK) ahead(first, total) else null,
            labels = labels.entries.sortedByDescending { it.value }.map { it.key to it.value },
            bestHour = (0..23).maxByOrNull { hours[it] + hours[(it + 1) % 24] }.takeIf { total.of(Kind.WORK) >= 5 * HOUR },
        )
    }

    /** Days that have begun and have a record. */
    private fun dates(first: LocalDate, last: LocalDate): List<LocalDate> {
        val a = maxOf(first, began)
        val b = minOf(last, days.today)
        return generateSequence(a) { it.plusDays(1) }.takeWhile { it <= b }.toList()
    }

    private fun ahead(monday: LocalDate, total: Totals): Long? {
        val before = monday.minusWeeks(1)
        if (began > before) return null
        val isThisWeek = days.today < monday.plusWeeks(1)
        val whole = if (isThisWeek) daysBetween(monday, days.today) else 7
        var sum = (0 until whole).sumOf { days.totals(before.plusDays(it.toLong())).of(Kind.WORK) }
        if (isThisWeek) {
            val d = days.today.minusWeeks(1)
            val from = days.start(d)
            sum += days.totals(from, minOf(from + (days.now - days.start(days.today)), days.end(d))).of(Kind.WORK)
        }
        return total.of(Kind.WORK) - sum
    }

    /** Averages leave out today, because it is not over. */
    fun average(p: Period, kind: Kind): Long? {
        val done = p.days.filter { it.first < days.today && (kind != Kind.SLEEP || it.second.of(Kind.SLEEP) > 0) }
        return if (done.isEmpty()) null else done.sumOf { it.second.of(kind) } / done.size
    }
}
