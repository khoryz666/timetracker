package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import java.util.Locale

/**
 * Deterministic receipts (spec 5.4): built from local data in well under 100 ms, no network.
 * They always compare with the user's own past, and say "first record" when there is none.
 */
object Receipts {
    private const val SEP = " · "

    private fun trend(now: Int, before: Int) = when {
        now > before -> "↑"
        now < before -> "↓"
        else -> "="
    }

    /** "Rust book: ch.8 done · 9/20 · this week 3 (last week 1) ↑" */
    fun learning(track: Track, units: List<TrackUnit>, doneNow: List<TrackUnit>, doneThisWeek: Int, doneLastWeek: Int, firstLog: Boolean, lang: Lang): String {
        val parts = mutableListOf<String>()
        val head = if (doneNow.isEmpty()) track.title else "${track.title}: ${doneNow.joinToString(", ") { it.title }} ${lang.t("done")}"
        parts += head
        if (units.isNotEmpty()) parts += "${units.count { it.status == UnitStatus.DONE || it.status == UnitStatus.WEAK }}/${units.size}"
        parts += if (firstLog) lang.t("first record")
        else lang.t("this week $doneThisWeek (last week $doneLastWeek) ") + trend(doneThisWeek, doneLastWeek)
        return parts.joinToString(SEP)
    }

    /** "Focus today 2h 03m · at least: ✓" (no streaks: rule 9). */
    fun focus(focusTodayMs: Long, minimumMet: Boolean?, lang: Lang): String = listOfNotNull(
        lang.t("Focus today ") + formatDuration(focusTodayMs, lang),
        minimumMet?.let { lang.t("at least: ") + if (it) "✓" else "✗" },
    ).joinToString(SEP)

    /** "Balance RM 4,210 · 30 days +RM 620 · RM 5,790 to goal · RM 970/month" */
    fun balance(balance: Long, net7: Long, net30: Long, goal: SavingsProgress?, currency: String, firstEntry: Boolean, lang: Lang): String {
        val locale = Locale.getDefault()
        val parts = mutableListOf(lang.t("Balance ") + formatMoney(balance, currency, locale))
        if (firstEntry) {
            parts += lang.t("first record")
        } else {
            parts += lang.t("7 days ") + formatMoneyDelta(net7, currency, locale)
            parts += lang.t("30 days ") + formatMoneyDelta(net30, currency, locale)
        }
        if (goal != null) {
            parts += if (goal.remainingMinor == 0L) lang.t("goal reached")
            else lang.t("") + formatMoney(goal.remainingMinor, currency, locale) + lang.t(" to goal") +
                (goal.requiredPerMonthMinor?.let { lang.t(" · ") + formatMoney(it, currency, locale) + lang.t("/month") } ?: "")
        }
        return parts.joinToString(SEP)
    }

    /** "Sleep 6h 40m · week average 7h 05m · in range 4/6 nights" */
    fun sleep(totalMin: Int, week: SleepWeek, lang: Lang): String = listOfNotNull(
        lang.t("Sleep ") + formatMinutes(totalMin.toLong(), lang),
        week.averageMin?.let { lang.t("week average ") + formatMinutes(it.toLong(), lang) },
        lang.t("in range ${week.nightsInRange}/${week.recorded} nights"),
    ).joinToString(SEP)

    /** "3 sessions this week (last week 2) ↑ · Goblet squat best 12 kg × 10 (last week 10 kg × 10)" */
    fun exercise(sessionsThisWeek: Int, sessionsLastWeek: Int, best: List<BestSet>, closest: GoalCriterion?, firstLog: Boolean, lang: Lang): String {
        val parts = mutableListOf<String>()
        parts += if (firstLog) lang.t("first record")
        else lang.t("workouts this week: $sessionsThisWeek (last week $sessionsLastWeek) ") + trend(sessionsThisWeek, sessionsLastWeek)
        best.take(3).forEach { b ->
            parts += "${b.name} ${b.now.describe()}" + (b.lastWeek?.let { lang.t(" (last week ") + it.describe() + lang.t(")") } ?: "")
        }
        closest?.let { parts += lang.t("next checkpoint: ") + it.label }
        return parts.joinToString(SEP)
    }

    /** "Project today 1h 20m · this week 6h · 3 commits today · milestones 2/7" */
    fun project(track: Track, focusTodayMs: Long, focusWeekMs: Long, commitsToday: Int, milestonesDone: Int, milestones: Int, lang: Lang): String = listOfNotNull(
        "${track.title} ${lang.t("today")} ${formatDuration(focusTodayMs, lang)}",
        lang.t("this week ") + formatDuration(focusWeekMs, lang),
        lang.t("$commitsToday commits today").takeIf { track.githubRepos.isNotEmpty() },
        (lang.t("milestones ") + "$milestonesDone/$milestones").takeIf { milestones > 0 },
    ).joinToString(SEP)
}

/** A lift's best set this week and the same lift's best last week. */
data class BestSet(val name: String, val now: SetScore, val lastWeek: SetScore?)

data class SetScore(val reps: Int?, val weightKg: Double?, val seconds: Int?) : Comparable<SetScore> {
    private val load get() = (weightKg ?: 0.0) * 1000 + (reps ?: 0) + (seconds ?: 0) / 10.0
    override fun compareTo(other: SetScore) = load.compareTo(other.load)

    fun describe(): String = listOfNotNull(
        weightKg?.let { (if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()) + " kg" },
        reps?.let { "× $it" },
        seconds?.let { "${it}s" },
    ).joinToString(" ")
}

/** Best set per exercise name (case-insensitive) across [logs], by weight then reps. */
fun bestSets(logs: List<LogEntry>): Map<String, Pair<String, SetScore>> =
    logs.mapNotNull { it.structured as? Structured.Exercise }
        .flatMap { e -> e.exercises.flatMap { item -> item.sets.map { item.name.trim() to SetScore(it.reps, it.weightKg, it.seconds) } } }
        .groupBy { it.first.lowercase() }
        .mapValues { (_, sets) -> sets.maxBy { it.second } }

/** This week's bests with last week's for comparison, in the order of this log's exercises. */
fun compareBestSets(thisLog: Structured.Exercise, thisWeek: List<LogEntry>, lastWeek: List<LogEntry>): List<BestSet> {
    val now = bestSets(thisWeek)
    val before = bestSets(lastWeek)
    return thisLog.exercises.mapNotNull { item ->
        val key = item.name.trim().lowercase()
        now[key]?.let { (name, score) -> BestSet(name, score, before[key]?.second) }
    }
}
