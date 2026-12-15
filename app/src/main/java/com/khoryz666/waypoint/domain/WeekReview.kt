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

/** "7 to 13 December" (English) or "12月7日至13日" (Chinese); [to] is inclusive. */
fun formatWeekRange(from: LocalDate, to: LocalDate, lang: Lang): String = when (lang) {
    Lang.EN -> {
        val month = to.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        when {
            from.year == to.year && from.month == to.month -> "${from.dayOfMonth} to ${to.dayOfMonth} $month"
            from.year == to.year -> "${from.dayOfMonth} ${from.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} to ${to.dayOfMonth} $month"
            else -> "${DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH).format(from)} to ${DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH).format(to)}"
        }
    }
    Lang.ZH -> if (from.month == to.month) {
        "${from.monthValue}月${from.dayOfMonth}日至${to.dayOfMonth}日"
    } else {
        "${from.monthValue}月${from.dayOfMonth}日至${to.monthValue}月${to.dayOfMonth}日"
    }
}

/** Short weekday for the review table: Mon..Sun or 周一..周日. */
fun shortWeekday(date: LocalDate, lang: Lang): String = when (lang) {
    Lang.EN -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    Lang.ZH -> "周" + "一二三四五六日"[date.dayOfWeek.value - 1]
}

/** Full weekday for prose: Monday or 星期一. */
fun longWeekday(date: LocalDate, lang: Lang): String = when (lang) {
    Lang.EN -> date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    Lang.ZH -> "星期" + "一二三四五六日"[date.dayOfWeek.value - 1]
}

/** "15 December" or "12月15日". */
fun formatReviewDate(date: LocalDate, lang: Lang): String = when (lang) {
    Lang.EN -> DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH).format(date)
    Lang.ZH -> "${date.monthValue}月${date.dayOfMonth}日"
}

private val numberWords = listOf(
    "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
    "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty",
)

/** Big review title: "Four of five" in English, localized count in Chinese. */
fun reviewHeadline(done: Int, planned: Int, lang: Lang): String = when (lang) {
    Lang.EN -> when {
        planned == 0 -> "No steps planned"
        done in numberWords.indices && planned in numberWords.indices ->
            numberWords[done].replaceFirstChar(Char::uppercase) + " of " + numberWords[planned]
        else -> "$done of $planned"
    }
    Lang.ZH -> when {
        planned == 0 -> "未安排步骤"
        else -> "$planned 步中完成 $done 步"
    }
}

/** Wording when a week has too little in Room to judge or summarise. */
fun thinDataMessage(lang: Lang): String =
    lang.t("Too little in your log this week yet.", "本周记录还太少。")

fun thinReviewMessage(lang: Lang): String =
    lang.t("Too little in your log this week to write a review.", "本周记录太少，无法生成回顾。")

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
                "You finished ${summary.stepsDone} of ${summary.stepsPlanned} steps.",
                "你完成了 ${summary.stepsPlanned} 步中的 ${summary.stepsDone} 步。",
            )
        backedByLog -> lang.t("You logged ${summary.entries} entries.", "你记录了 ${summary.entries} 条。")
        else -> lang.t("No log entries back this week up.", "本周没有记录可作依据。")
    }
    val gotInWay = when {
        missed.isNotEmpty() -> {
            val day = longWeekday(missed.first().date, lang)
            val shortNight = missed.first().sleepMin?.let { it < 420 } == true
            if (shortNight) lang.t("You missed $day after a short night.", "你在 $day 没做完，前一晚睡得少。")
            else lang.t("You missed $day.", "你在 $day 没做完。")
        }
        summary.rows.any { it.sleepMin != null && it.sleepMin < 420 } -> {
            val short = summary.rows.first { it.sleepMin != null && it.sleepMin < 420 }
            lang.t("One short night on ${longWeekday(short.date, lang)}.", "${longWeekday(short.date, lang)} 睡得少。")
        }
        else -> lang.t("Nothing got in the way.", "没有明显阻碍。")
    }
    val suggestion = generateCoachSuggestion(summary, openUnits, currentStep, today, lang)
    val change = suggestion?.text ?: when {
        doneRows.isNotEmpty() && summary.stepsDone >= summary.stepsPlanned -> lang.t("Keep the same plan.", "保持现在的计划。")
        else -> lang.t("Keep the plan and log again next week.", "保持计划，下周继续记录。")
    }
    return ReviewDraft(worked, gotInWay, change, thin = false)
}
