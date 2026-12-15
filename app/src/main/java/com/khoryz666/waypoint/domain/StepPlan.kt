package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.data.TrackUnit
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** One small step that fits a single sitting (03 FirstSteps). */
data class StepPlan(
    val title: String,
    val proof: String = "",
    val after: String = "",
    val place: String = "",
    val minutes: Int? = null,
)

/** Editable fields of splitting one step into two smaller ones. */
data class StepSplit(
    val firstTitle: String,
    val firstProof: String,
    val firstAfter: String,
    val firstPlace: String,
    val firstMinutes: Int?,
    val secondTitle: String,
    val secondProof: String,
    val secondAfter: String,
    val secondPlace: String,
    val secondMinutes: Int?,
)

fun isStepDone(unit: TrackUnit): Boolean = unit.status == UnitStatus.DONE || unit.status == UnitStatus.WEAK

/** The first step not done yet. Overdue steps stay current until finished (03/08). */
fun currentStep(units: List<TrackUnit>): TrackUnit? =
    units.sortedBy { it.order }.firstOrNull { !isStepDone(it) }

/** The next unfinished step after [step], in route order. */
fun nextStep(units: List<TrackUnit>, step: TrackUnit): TrackUnit? =
    units.sortedBy { it.order }.firstOrNull { it.order > step.order && !isStepDone(it) }

fun defaultSplit(step: TrackUnit, lang: Lang): StepSplit {
    val firstMinutes = step.minutes?.let { (it / 2).coerceAtLeast(1) }
    val secondMinutes = step.minutes?.let { (it - (firstMinutes ?: 0)).coerceAtLeast(1) }
    return StepSplit(
        firstTitle = step.title,
        firstProof = step.proof,
        firstAfter = step.after,
        firstPlace = step.place,
        firstMinutes = firstMinutes,
        secondTitle = lang.t("${step.title} (part 2)", "${step.title}（第 2 部分）"),
        secondProof = step.proof,
        secondAfter = step.after,
        secondPlace = step.place,
        secondMinutes = secondMinutes,
    )
}

/** The edited first half keeps the row and order; the second half is a new row right after it. */
fun splitUnit(step: TrackUnit, split: StepSplit): Pair<TrackUnit, TrackUnit> {
    val first = step.copy(
        title = split.firstTitle.trim(),
        proof = split.firstProof.trim(),
        after = split.firstAfter.trim(),
        place = split.firstPlace.trim(),
        minutes = split.firstMinutes,
        status = UnitStatus.TODO,
        doneAt = null,
        nextReviewAt = null,
        reviewStep = 0,
    )
    val second = first.copy(
        id = 0,
        order = step.order + 1,
        title = split.secondTitle.trim(),
        proof = split.secondProof.trim(),
        after = split.secondAfter.trim(),
        place = split.secondPlace.trim(),
        minutes = split.secondMinutes,
        scheduledFor = step.scheduledFor?.plusDays(1),
    )
    return first to second
}

/** Dates on goal screens: "10 January" in English, "1月10日" in Chinese. */
fun formatGoalDate(date: LocalDate, lang: Lang): String =
    if (lang == Lang.ZH) DateTimeFormatter.ofPattern("M月d日", Locale.SIMPLIFIED_CHINESE).format(date)
    else DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH).format(date)

/**
 * Timing label under a route step, truthful to Room: Today/Yesterday/Tomorrow, weekday or date.
 * The current step that was due on a past day says "Late" and stays current.
 */
fun stepTimingLabel(
    unit: TrackUnit,
    isCurrent: Boolean,
    today: LocalDate,
    doneDate: LocalDate?,
    lang: Lang,
): String {
    fun relative(date: LocalDate): String {
        val days = ChronoUnit.DAYS.between(today, date)
        return when (days) {
            0L -> lang.t("Today", "今天")
            -1L -> lang.t("Yesterday", "昨天")
            1L -> lang.t("Tomorrow", "明天")
            in 2..6 -> DateTimeFormatter.ofPattern("EEEE", if (lang == Lang.ZH) Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH).format(date)
            else -> formatGoalDate(date, lang)
        }
    }
    return when {
        isStepDone(unit) -> (doneDate ?: unit.scheduledFor)?.let(::relative) ?: lang.t("Done", "已完成")
        isCurrent -> when {
            unit.scheduledFor == null -> lang.t("Today", "今天")
            unit.scheduledFor.isBefore(today) -> lang.t("Late", "逾期")
            else -> relative(unit.scheduledFor)
        }
        else -> unit.scheduledFor?.let(::relative) ?: lang.t("Later", "之后")
    }
}
