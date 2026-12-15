package com.khoryz666.waypoint.ui.coach

import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.CoachMessage
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.AppClock
import com.khoryz666.waypoint.domain.CoachAction
import com.khoryz666.waypoint.domain.CoachKind
import com.khoryz666.waypoint.domain.CoachQuestion
import com.khoryz666.waypoint.domain.CoachReply
import com.khoryz666.waypoint.domain.CoachRole
import com.khoryz666.waypoint.domain.CoachSuggestion
import com.khoryz666.waypoint.domain.CareGate
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.ReviewSource
import com.khoryz666.waypoint.domain.RoomSummary
import com.khoryz666.waypoint.domain.SuggestionKind
import com.khoryz666.waypoint.domain.WaypointJson
import com.khoryz666.waypoint.domain.currentStep
import com.khoryz666.waypoint.domain.defaultSplit
import com.khoryz666.waypoint.domain.generateCoachSuggestion
import com.khoryz666.waypoint.domain.isStepDone
import com.khoryz666.waypoint.domain.localCoachReply
import com.khoryz666.waypoint.domain.tooThinForCoach
import com.khoryz666.waypoint.ui.goals.GoalRepository
import com.khoryz666.waypoint.llm.AiClient
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.llm.AiResult
import com.khoryz666.waypoint.llm.checkRoomNumbers
import com.khoryz666.waypoint.llm.decodeAiJson
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Strict schema for the coach reply (rule 3): no extra fields, no invented numbers. */
@Serializable
data class CoachAiReply(
    val headline: String,
    val answer: String,
    val evidence: List<String>,
)

data class CoachTurn(
    val hardDay: Boolean = false,
    val error: AiError? = null,
    val usedLocal: Boolean = true,
)

/** Local rules plus optional DeepSeek wording for 09-Coach, with Room persistence in coach_messages. */
class CoachService(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val ai: AiClient,
    private val clock: AppClock,
    private val weeks: WeekSummaryRepository,
    private val goals: GoalRepository,
) {
    /** Strictly increasing message time, so Room ordering stays stable even with a fixed clock. */
    private suspend fun nextAt(): Long {
        val last = db.coach().all().maxOfOrNull { it.createdAt } ?: return clock.now()
        return maxOf(clock.now(), last + 1)
    }

    private suspend fun activePlan(): Pair<List<TrackUnit>, TrackUnit?> {
        val active = db.tracks().active().firstOrNull()
        val units = active?.let { db.units().forTrack(it.id) }.orEmpty().sortedBy { it.order }
        return units to currentStep(units)
    }

    private suspend fun disagreedKinds(): Set<SuggestionKind> =
        db.coach().all()
            .filter { it.kind == CoachKind.SUGGESTION && it.accepted == false }
            .mapNotNull { CoachSuggestion.decode(it.text).first }
            .toSet()

    private suspend fun localReply(
        summary: RoomSummary,
        lang: Lang,
        question: CoachQuestion? = null,
        userText: String? = null,
    ): CoachReply {
        val (units, current) = activePlan()
        return localCoachReply(
            summary = summary,
            lang = lang,
            question = question,
            userText = userText,
            openUnits = units,
            currentStep = current,
            today = clock.today(),
            disagreed = disagreedKinds(),
        )
    }

    private suspend fun insertReply(reply: CoachReply, source: ReviewSource) {
        db.coach().insert(
            CoachMessage(
                role = CoachRole.COACH,
                kind = CoachKind.MESSAGE,
                text = reply.asText(),
                source = source,
                refs = reply.refs,
                createdAt = nextAt(),
            ),
        )
        // Skip a change already on screen or already applied, so "Add it" can't apply it twice.
        val shown = db.coach().all().filter { it.kind == CoachKind.SUGGESTION && it.accepted != false }.map { it.text }.toSet()
        reply.suggestion?.takeIf { it.encoded() !in shown }?.let { suggestion ->
            db.coach().insert(
                CoachMessage(
                    role = CoachRole.COACH,
                    kind = CoachKind.SUGGESTION,
                    text = suggestion.encoded(),
                    source = ReviewSource.LOCAL,
                    refs = emptyList(),
                    accepted = null,
                    createdAt = nextAt(),
                ),
            )
        }
    }

    /** Seeds the conversation with fixed on-device findings when Room has no coach messages yet. */
    suspend fun ensureInitialFinding() {
        if (db.coach().all().isNotEmpty()) return
        val summary = weeks.currentWeek()
        val lang = settings.current().profile.language
        insertReply(localReply(summary, lang), ReviewSource.LOCAL)
    }

    /** Answers a fixed on-device question (AI off list) without any network call. */
    suspend fun askQuestion(question: CoachQuestion, displayText: String) {
        val lang = settings.current().profile.language
        val summary = weeks.currentWeek()
        db.coach().insert(
            CoachMessage(
                role = CoachRole.USER,
                kind = CoachKind.MESSAGE,
                text = displayText,
                source = ReviewSource.LOCAL,
                createdAt = nextAt(),
            ),
        )
        insertReply(localReply(summary, lang, question = question), ReviewSource.LOCAL)
    }

    /**
     * Sends one user message. Rule 8 distress check runs first; on a match no AI client call is
     * made. When AI is on and a key is saved, only RoomSummary JSON and the message are sent.
     */
    suspend fun sendText(text: String): CoachTurn {
        val clean = text.trim()
        if (clean.isEmpty()) return CoachTurn()
        val s = settings.current()
        val lang = s.profile.language
        db.coach().insert(
            CoachMessage(
                role = CoachRole.USER,
                kind = CoachKind.MESSAGE,
                text = clean,
                source = ReviewSource.LOCAL,
                createdAt = nextAt(),
            ),
        )
        if (CareGate.shouldOpenHardDay(clean)) return CoachTurn(hardDay = true)

        val summary = weeks.currentWeek()
        val aiOn = s.aiEnabled && s.hasApiKey
        if (aiOn && !tooThinForCoach(summary)) {
            val result = ai.complete(
                system = COACH_SYSTEM,
                user = coachUserMessage(summary, clean),
                maxTokens = 450,
                json = true,
            )
            when (val validated = validateCoachReply(result, summary)) {
                is AiResult.Ok -> {
                    val r = validated.value
                    val suggestion = localReply(summary, lang, userText = clean).suggestion
                    insertReply(
                        CoachReply(
                            headline = r.headline.trim(),
                            body = listOf(r.answer.trim()) + r.evidence.map { it.trim() }.filter { it.isNotEmpty() },
                            refs = summary.logIds,
                            suggestion = suggestion,
                        ),
                        ReviewSource.AI,
                    )
                    return CoachTurn(error = null, usedLocal = false)
                }
                is AiResult.Err -> {
                    insertReply(localReply(summary, lang, userText = clean), ReviewSource.LOCAL)
                    return CoachTurn(error = validated.error, usedLocal = true)
                }
            }
        }
        insertReply(localReply(summary, lang, userText = clean), ReviewSource.LOCAL)
        return CoachTurn()
    }

    /** "Add it": applies the typed change to Room via GoalRepository and marks the card accepted. */
    suspend fun acceptSuggestion(message: CoachMessage, lang: Lang): Boolean {
        if (message.kind != CoachKind.SUGGESTION) return false
        val applied = applyEncoded(message.text, lang)
        db.coach().update(message.copy(accepted = true))
        db.coach().insert(
            CoachMessage(
                role = CoachRole.COACH,
                kind = CoachKind.MESSAGE,
                text = lang.t("Added to your route."),
                source = ReviewSource.LOCAL,
                createdAt = nextAt(),
            ),
        )
        return applied
    }

    /** "I disagree": records the disagreement, never caves to please, and skips the point next time. */
    suspend fun disagree(message: CoachMessage, lang: Lang) {
        if (message.kind != CoachKind.SUGGESTION) return
        db.coach().update(message.copy(accepted = false))
        db.coach().insert(
            CoachMessage(
                role = CoachRole.USER,
                kind = CoachKind.DISAGREEMENT,
                text = lang.t("I disagree"),
                source = ReviewSource.LOCAL,
                createdAt = nextAt(),
            ),
        )
        db.coach().insert(
            CoachMessage(
                role = CoachRole.COACH,
                kind = CoachKind.MESSAGE,
                text = lang.t("Noted. I won't repeat it."),
                source = ReviewSource.LOCAL,
                createdAt = nextAt(),
            ),
        )
    }

    private suspend fun applyEncoded(encoded: String, lang: Lang): Boolean {
        val parts = encoded.split('|')
        val kind = parts.getOrNull(0)?.let { runCatching { SuggestionKind.valueOf(it) }.getOrNull() } ?: return false
        return when (kind) {
            SuggestionKind.MAKE_SMALLER -> {
                val unit = parts.getOrNull(1)?.toLongOrNull()?.let { db.units().get(it) } ?: return false
                goals.splitStep(unit, defaultSplit(unit, lang))
                true
            }
            SuggestionKind.MOVE_STEP -> {
                val unit = parts.getOrNull(1)?.toLongOrNull()?.let { db.units().get(it) } ?: return false
                val date = parts.getOrNull(2)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return false
                goals.saveStep(unit.copy(scheduledFor = date))
                true
            }
            SuggestionKind.SPARE_DAY -> {
                val date = parts.getOrNull(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return false
                val active = db.tracks().active().firstOrNull() ?: return false
                db.units().forTrack(active.id)
                    .filter { !isStepDone(it) && it.scheduledFor == date }
                    .forEach { goals.saveStep(it.copy(scheduledFor = date.plusDays(1))) }
                true
            }
        }
    }

    companion object {
        val COACH_SYSTEM = """
            You are Waypoint's coach. Be a fair expert, plain and brief.
            Order: the honest answer first, then the evidence, then at most one change.
            One criticism at a time, about the plan or behaviour, never the person.
            Praise only for something in the log. If the user's claim disagrees with the summary, say so plainly.
            Say when the data is too thin. Give no medical, legal or investment advice.
            Use only the numbers in the RoomSummary JSON; never invent a number and avoid calendar dates written as digits.
            Reply as one JSON object only: {"headline":"...","answer":"...","evidence":["..."]}.
        """.trimIndent()

        fun coachUserMessage(summary: RoomSummary, text: String): String =
            "RoomSummary:\n${WaypointJson.encodeToString(RoomSummary.serializer(), summary)}\n\nUser message:\n$text"

        fun validateCoachReply(result: AiResult<String>, summary: RoomSummary): AiResult<CoachAiReply> {
            val parsed = result.decodeAiJson(CoachAiReply.serializer())
            if (parsed is AiResult.Err) return parsed
            val reply = (parsed as AiResult.Ok).value
            if (reply.headline.isBlank() || reply.answer.isBlank() || reply.evidence.isEmpty() ||
                reply.evidence.any { it.isBlank() }
            ) {
                return AiResult.Err(AiError.BAD_RESPONSE, "empty or missing fields")
            }
            val all = (listOf(reply.headline, reply.answer) + reply.evidence).joinToString("\n")
            return when (val checked = checkRoomNumbers(all, summary)) {
                is AiResult.Err -> checked
                is AiResult.Ok -> AiResult.Ok(reply)
            }
        }
    }
}
