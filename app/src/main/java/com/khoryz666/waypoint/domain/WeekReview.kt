package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.data.BalanceEvent
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.Session
import com.khoryz666.waypoint.data.SleepRecord
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Raw Room rows for one week. [until] is exclusive (seven days after [from]). */
class WeekSummaryInput(
    val from: LocalDate,
    val until: LocalDate,
    val tracks: List<Track>,
    val units: List<TrackUnit>,
    val logs: List<LogEntry>,
    val sessions: List<Session>,
    val sleep: List<SleepRecord>,
    val balance: List<BalanceEvent>,
    val now: Long,
)

/** The week containing [anchor] for a week starting on [weekStart]: [start, start + 7 days). */
fun weekRange(anchor: LocalDate, weekStart: DayOfWeek): Pair<LocalDate, LocalDate> {
    val start = anchor.weekStart(weekStart)
    return start to start.plusDays(7)
}

/**
 * Builds the weekly RoomSummary (rule 3, rule 7) in Kotlin. Days with a done step are "done",
 * planned past days with no done step are "missed", and days without a planned step or still in
 * the future are "free". Spending is the positive magnitude of negative DELTA rows.
 */
fun buildWeekSummary(input: WeekSummaryInput, clock: AppClock): RoomSummary {
    val from = input.from
    val until = input.until
    val range = clock.bounds(from, until)
    val today = clock.dateOf(input.now)
    val active = input.tracks.filter { it.status == TrackStatus.ACTIVE }.sortedBy { it.createdAt }
    val goal = active.firstOrNull()
    val relevantUnits = goal?.let { g -> input.units.filter { it.trackId == g.id } } ?: input.units
    val doneInWeek = relevantUnits.filter { it.doneAt != null && it.doneAt in range }
    val plannedInWeek = relevantUnits.filter { it.scheduledFor != null && it.scheduledFor >= from && it.scheduledFor < until }
    val weekUnits = (doneInWeek + plannedInWeek).distinctBy { it.id }

    val logs = input.logs.filter { it.deletedAt == null && it.occurredAt >= range.start && it.occurredAt < range.end }
    val sessions = input.sessions.filter { val end = it.endOrNow(input.now); end >= range.start && end < range.end }
    val sleep = input.sleep.filter { it.date >= from && it.date < until }

    val rows = generateSequence(from) { it.plusDays(1) }.takeWhile { it < until }.map { date ->
        val doneHere = relevantUnits.filter { it.doneAt != null && clock.dateOf(it.doneAt) == date }.sortedBy { it.order }
        val plannedHere = relevantUnits.filter { it.scheduledFor == date && doneHere.none { d -> d.id == it.id } }.sortedBy { it.order }
        val status = when {
            doneHere.isNotEmpty() -> "done"
            plannedHere.isNotEmpty() && date.isBefore(today) -> "missed"
            else -> "free"
        }
        val title = when {
            doneHere.isNotEmpty() -> doneHere.first().title
            plannedHere.isNotEmpty() -> plannedHere.first().title
            else -> ""
        }
        val focusMs = sessions.filter { clock.dateOf(it.endOrNow(input.now)) == date }.sumOf { it.durationMs(input.now) }
        WeekRow(
            date = date,
            step = title,
            status = status,
            focusMin = (focusMs / MINUTE_MS).toInt(),
            sleepMin = sleep.firstOrNull { it.date == date }?.totalMin,
        )
    }.toList()

    val month = YearMonth.from(today)
    val spending = input.balance.filter { it.deletedAt == null && it.kind == BalanceKind.DELTA && it.amount < 0 }
    val todaySpending = spending.filter { clock.dateOf(it.occurredAt) == today }.sumOf { -it.amount }
    val monthSpending = spending.filter { YearMonth.from(clock.dateOf(it.occurredAt)) == month }.sumOf { -it.amount }

    return RoomSummary(
        from = from,
        to = until.minusDays(1),
        goalTitle = goal?.title.orEmpty(),
        stepsDone = doneInWeek.size,
        stepsPlanned = weekUnits.size,
        focusMin = rows.sumOf { it.focusMin },
        entries = logs.size,
        sleepNights = sleep.size,
        sleepAvgMin = sleep.takeIf { it.isNotEmpty() }?.map { it.totalMin }?.average()?.toInt(),
        spendingTodayMinor = todaySpending,
        spendingMonthMinor = monthSpending,
        rows = rows,
        logIds = logs.map { it.id }.sorted(),
    )
}

/** "7 to 13 December"; [to] is inclusive. */
fun formatWeekRange(from: LocalDate, to: LocalDate, lang: Lang): String {
    val month = to.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    return when {
        from.year == to.year && from.month == to.month -> "${from.dayOfMonth} to ${to.dayOfMonth} $month"
        from.year == to.year -> "${from.dayOfMonth} ${from.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} to ${to.dayOfMonth} $month"
        else -> "${DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH).format(from)} to ${DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH).format(to)}"
    }
}

/** Short weekday for the review table: Mon..Sun. */
fun shortWeekday(date: LocalDate, lang: Lang): String = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)

/** Full weekday for prose: Monday. */
fun longWeekday(date: LocalDate, lang: Lang): String = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

/** "15 December". */
fun formatReviewDate(date: LocalDate, lang: Lang): String = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH).format(date)

private val numberWords = listOf(
    "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
    "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty",
)

/** Big review title: "Four of five". */
fun reviewHeadline(done: Int, planned: Int, lang: Lang): String = when {
    planned == 0 -> "No steps planned"
    done in numberWords.indices && planned in numberWords.indices ->
        numberWords[done].replaceFirstChar(Char::uppercase) + " of " + numberWords[planned]
    else -> "$done of $planned"
}

/** Wording when a week has too little in Room to judge or summarise. */
fun thinDataMessage(lang: Lang): String =
    lang.t("Too little in your log this week yet.")

fun thinReviewMessage(lang: Lang): String =
    lang.t("Too little in your log this week to write a review.")

/** The local, fixed-rule review draft shown before the user taps Use this. */
data class ReviewDraft(
    val whatWorked: String = "",
    val whatGotInWay: String = "",
    val change: String = "",
    val thin: Boolean = false,
)

/**
 * Fixed-rule weekly review text from a RoomSummary. Content is only what the rows support; when
 * the week is too thin it says so and invents nothing. [openUnits] and [currentStep] are used to
 * propose the same typed step change the coach would propose.
 */
fun localReviewDraft(
    summary: RoomSummary,
    openUnits: List<TrackUnit>,
    currentStep: TrackUnit?,
    today: LocalDate,
    lang: Lang,
): ReviewDraft {
    if (tooThinForCoach(summary)) {
        return ReviewDraft(thin = true)
    }
    val missed = summary.rows.filter { it.status == "missed" }
    val doneRows = summary.rows.filter { it.status == "done" }
    val backedByLog = summary.entries > 0 && summary.logIds.isNotEmpty()

    val worked = when {
        backedByLog && summary.stepsDone > 0 ->
            lang.t(
                "You finished ${summary.stepsDone} of ${summary.stepsPlanned} ${if (summary.stepsPlanned == 1) "step" else "steps"}.",
            )
        backedByLog -> lang.t("You logged ${summary.entries} entries.")
        else -> lang.t("No log entries back this week up.")
    }
    val gotInWay = when {
        missed.isNotEmpty() -> {
            val day = longWeekday(missed.first().date, lang)
            val shortNight = missed.first().sleepMin?.let { it < 420 } == true
            if (shortNight) lang.t("You missed $day after a short night.")
            else lang.t("You missed $day.")
        }
        summary.rows.any { it.sleepMin != null && it.sleepMin < 420 } -> {
            val short = summary.rows.first { it.sleepMin != null && it.sleepMin < 420 }
            lang.t("One short night on ${longWeekday(short.date, lang)}.")
        }
        else -> lang.t("Nothing got in the way.")
    }
    val suggestion = generateCoachSuggestion(summary, openUnits, currentStep, today, lang)
    val change = suggestion?.text ?: when {
        doneRows.isNotEmpty() && summary.stepsDone >= summary.stepsPlanned -> lang.t("Keep the same plan.")
        else -> lang.t("Keep the plan and log again next week.")
    }
    return ReviewDraft(worked, gotInWay, change, thin = false)
}
