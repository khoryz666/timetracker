package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.data.LocalDateSerializer
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** One day row of a week summary, calculated in Kotlin from Room before any AI prose. */
@Serializable
data class WeekRow(
    @Serializable(with = LocalDateSerializer::class) val date: LocalDate,
    val step: String,
    val status: String,
    val focusMin: Int,
    val sleepMin: Int?,
)

/**
 * The only data an AI call about a plan or review receives (rule 3, rule 7): totals and rows
 * calculated from Room. Prose may quote numbers that appear here and nothing else.
 */
@Serializable
data class RoomSummary(
    @Serializable(with = LocalDateSerializer::class) val from: LocalDate,
    @Serializable(with = LocalDateSerializer::class) val to: LocalDate,
    val goalTitle: String = "",
    val stepsDone: Int = 0,
    val stepsPlanned: Int = 0,
    val focusMin: Int = 0,
    val entries: Int = 0,
    val sleepNights: Int = 0,
    val sleepAvgMin: Int? = null,
    val spendingTodayMinor: Long = 0,
    val spendingMonthMinor: Long = 0,
    val rows: List<WeekRow> = emptyList(),
    val logIds: List<Long> = emptyList(),
) {
    /** Every number that appears in this summary, for the AI number check (rule 3). */
    fun numbers(): Set<Int> = buildSet {
        add(stepsDone); add(stepsPlanned); add(focusMin); add(entries); add(sleepNights)
        sleepAvgMin?.let(::add)
        add((spendingTodayMinor / 100).toInt()); add((spendingMonthMinor / 100).toInt())
        rows.forEach { add(it.focusMin); it.sleepMin?.let(::add) }
    }
}
