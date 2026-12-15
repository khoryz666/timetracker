package com.khoryz666.waypoint.ui.review

import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.Review
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.domain.AppClock
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.ReviewDraft
import com.khoryz666.waypoint.domain.ReviewSource
import com.khoryz666.waypoint.domain.RoomSummary
import com.khoryz666.waypoint.domain.WaypointJson
import com.khoryz666.waypoint.domain.currentStep
import com.khoryz666.waypoint.domain.localReviewDraft
import com.khoryz666.waypoint.domain.thinReviewMessage
import com.khoryz666.waypoint.domain.weekRange
import com.khoryz666.waypoint.domain.weekStart
import com.khoryz666.waypoint.llm.AiClient
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.llm.AiResult
import com.khoryz666.waypoint.llm.checkRoomNumbers
import com.khoryz666.waypoint.llm.decodeAiJson
import com.khoryz666.waypoint.ui.coach.WeekSummaryRepository
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Strict schema for the optional AI review draft (rule 3). */
@Serializable
data class ReviewAiDraft(
    val whatWorked: String,
    val whatGotInWay: String,
    val change: String,
)

data class ReviewV4Loaded(
    val weekStart: LocalDate,
    val weekEnd: LocalDate,
    val summary: RoomSummary,
    val existing: Review?,
    val draft: ReviewDraft,
    val writtenBy: ReviewSource,
    val thin: Boolean,
    val thinMessage: String,
    val aiError: AiError?,
    val saved: Boolean,
)

/** Local rules and optional DeepSeek review prose from RoomSummary only, persisted in Room. */
class ReviewV4Service(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val ai: AiClient,
    private val clock: AppClock,
    private val weeks: WeekSummaryRepository,
    private val store: ReviewV4Store,
    private val statsJson: suspend (LocalDate) -> String = { "{}" },
) {
    private suspend fun activePlan(): Pair<List<com.khoryz666.waypoint.data.TrackUnit>, com.khoryz666.waypoint.data.TrackUnit?> {
        val active = db.tracks().active().firstOrNull()
        val units = active?.let { db.units().forTrack(it.id) }.orEmpty().sortedBy { it.order }
        return units to currentStep(units)
    }

    suspend fun load(): ReviewV4Loaded {
        val s = settings.current()
        val lang = s.profile.language
        val today = clock.today()
        val start = today.weekStart(s.profile.weekStart)
        val end = start.plusDays(6)
        val summary = weeks.summaryFor(start)
        val existing = store.findWeek(start)

        if (existing != null && existing.submittedAt != null) {
            val blanks = existing.whatWorked.isBlank() && existing.whatGotInWay.isBlank() && existing.change.isBlank()
            val thin = blanks && (existing.narrative.isBlank() || existing.narrative == thinReviewMessage(lang))
            val draft = when {
                thin -> ReviewDraft(thin = true)
                blanks -> ReviewDraft(whatWorked = existing.narrative)
                else -> ReviewDraft(existing.whatWorked, existing.whatGotInWay, existing.change)
            }
            return ReviewV4Loaded(
                weekStart = start,
                weekEnd = end,
                summary = summary,
                existing = existing,
                draft = draft,
                writtenBy = existing.writtenBy,
                thin = thin,
                thinMessage = existing.narrative,
                aiError = null,
                saved = true,
            )
        }

        val (units, current) = activePlan()
        val local = localReviewDraft(summary, units, current, today, lang)
        if (local.thin) {
            return ReviewV4Loaded(
                weekStart = start,
                weekEnd = end,
                summary = summary,
                existing = existing,
                draft = local,
                writtenBy = ReviewSource.LOCAL,
                thin = true,
                thinMessage = thinReviewMessage(lang),
                aiError = null,
                saved = false,
            )
        }
        val aiOn = s.aiEnabled && s.hasApiKey
        if (aiOn) {
            val result = ai.complete(
                system = REVIEW_V4_SYSTEM,
                user = WaypointJson.encodeToString(RoomSummary.serializer(), summary),
                maxTokens = 500,
                json = true,
            )
            return when (val validated = validateDraft(result, summary)) {
                is AiResult.Ok -> ReviewV4Loaded(
                    weekStart = start,
                    weekEnd = end,
                    summary = summary,
                    existing = existing,
                    draft = validated.value,
                    writtenBy = ReviewSource.AI,
                    thin = false,
                    thinMessage = "",
                    aiError = null,
                    saved = false,
                )
                is AiResult.Err -> ReviewV4Loaded(
                    weekStart = start,
                    weekEnd = end,
                    summary = summary,
                    existing = existing,
                    draft = local,
                    writtenBy = ReviewSource.LOCAL,
                    thin = false,
                    thinMessage = "",
                    aiError = validated.error,
                    saved = false,
                )
            }
        }
        return ReviewV4Loaded(
            weekStart = start,
            weekEnd = end,
            summary = summary,
            existing = existing,
            draft = local,
            writtenBy = ReviewSource.LOCAL,
            thin = false,
            thinMessage = "",
            aiError = null,
            saved = false,
        )
    }

    suspend fun save(loaded: ReviewV4Loaded, draft: ReviewDraft, writtenBy: ReviewSource, lang: Lang): Review {
        val stats = runCatching { statsJson(loaded.weekStart) }.getOrDefault("{}")
        return store.saveWeek(
            start = loaded.weekStart,
            end = loaded.weekEnd,
            stats = stats,
            draft = draft,
            writtenBy = writtenBy,
            thinMessage = thinReviewMessage(lang),
        )
    }

    companion object {
        val REVIEW_V4_SYSTEM = """
            You write a short weekly review for Waypoint from the RoomSummary JSON only.
            Give: one thing that worked, one thing that got in the way, and one change for next week.
            Be plain and fair. Praise only what the log supports; one criticism about plan or behaviour, never the person.
            Say when the data is too thin. Give no medical, legal or investment advice.
            Use only numbers present in the RoomSummary JSON; never invent a number and avoid calendar dates written as digits.
            Reply as one JSON object only: {"whatWorked":"...","whatGotInWay":"...","change":"..."}.
        """.trimIndent()

        fun validateDraft(result: AiResult<String>, summary: RoomSummary): AiResult<ReviewDraft> {
            val parsed = result.decodeAiJson(ReviewAiDraft.serializer())
            if (parsed is AiResult.Err) return parsed
            val d = (parsed as AiResult.Ok).value
            if (d.whatWorked.isBlank() || d.whatGotInWay.isBlank() || d.change.isBlank()) {
                return AiResult.Err(AiError.BAD_RESPONSE, "empty field")
            }
            val all = listOf(d.whatWorked, d.whatGotInWay, d.change).joinToString("\n")
            return when (val checked = checkRoomNumbers(all, summary)) {
                is AiResult.Err -> checked
                is AiResult.Ok -> AiResult.Ok(
                    ReviewDraft(
                        whatWorked = d.whatWorked.trim(),
                        whatGotInWay = d.whatGotInWay.trim(),
                        change = d.change.trim(),
                    ),
                )
            }
        }
    }
}
