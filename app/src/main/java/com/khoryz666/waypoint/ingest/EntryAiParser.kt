package com.khoryz666.waypoint.ingest

import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.domain.AppClock
import com.khoryz666.waypoint.domain.DistressCheck
import com.khoryz666.waypoint.domain.EntryDraft
import com.khoryz666.waypoint.domain.EntryRules
import com.khoryz666.waypoint.domain.EntryType
import com.khoryz666.waypoint.domain.ParseResult
import com.khoryz666.waypoint.llm.AiClient
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.llm.AiJson
import com.khoryz666.waypoint.llm.AiResult
import com.khoryz666.waypoint.llm.DEEPSEEK_MODEL
import com.khoryz666.waypoint.llm.decodeAiJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate

/** What the optional AI fallback produced for one Uncertain/Unparsed entry (rule 2). */
sealed interface EntryAiOutcome {
    /** A validated draft for the editable confirm card. Never saved by this parser. */
    data class Entry(val draft: EntryDraft) : EntryAiOutcome

    /** DeepSeek failed; the caller keeps the local card and shows the mapped inline message. */
    data class Error(val error: AiError) : EntryAiOutcome

    /** The local distress check matched: open the hard day screen and never call AI. */
    data class HardDay(val raw: String) : EntryAiOutcome

    /** Confident local results, AI off, or no key: the local flow completes unchanged. */
    data object Skipped : EntryAiOutcome
}

/** One strict reply from DeepSeek; extra keys and wrong JSON types fail decoding (rule 3). */
@Serializable
internal data class AiEntryJson(
    val type: String,
    val title: String? = null,
    val note: String? = null,
    val minutes: Int? = null,
    val amountMinor: Long? = null,
    val date: String? = null,
    val bed: String? = null,
    val wake: String? = null,
)

/**
 * Connects DeepSeek to the Log flow's Uncertain/Unparsed confirm card only (rules 1, 2, 3, 8).
 * Sends just the entry text plus today's date and currency. Any failure leaves the local card
 * untouched; a valid reply only fills the editable card, so nothing is saved here.
 */
class EntryAiParser(
    private val ai: AiClient,
    private val clock: AppClock,
    private val settings: suspend () -> Settings,
) {
    suspend fun parse(local: ParseResult, onHardDay: () -> Unit = {}): EntryAiOutcome {
        if (local is ParseResult.Confident) return EntryAiOutcome.Skipped
        if (DistressCheck.matches(local.raw)) {
            onHardDay()
            return EntryAiOutcome.HardDay(local.raw)
        }
        val current = settings()
        if (!available(current)) return EntryAiOutcome.Skipped
        val today = clock.today()
        val reply = ai.complete(
            system = SYSTEM_PROMPT,
            user = "Today: $today\nCurrency: ${current.profile.currency}\nEntry: ${local.raw}",
            maxTokens = 300,
            json = true,
            model = DEEPSEEK_MODEL,
        )
        val strictReply = when (reply) {
            is AiResult.Ok -> if (strictFieldTypes(reply.value)) reply else AiResult.Err(AiError.BAD_RESPONSE, "wrong field type")
            is AiResult.Err -> reply
        }
        return when (val decoded = strictReply.decodeAiJson(AiEntryJson.serializer(), AiJson)) {
            is AiResult.Ok -> when (val validated = validate(decoded.value, local.raw, today)) {
                is AiResult.Ok -> EntryAiOutcome.Entry(validated.value)
                is AiResult.Err -> EntryAiOutcome.Error(AiError.BAD_RESPONSE)
            }
            is AiResult.Err -> EntryAiOutcome.Error(decoded.error)
        }
    }

    /** kotlinx's lenient number parser accepts quoted integers; reject wrong JSON primitive types. */
    private fun strictFieldTypes(reply: String): Boolean {
        val root = runCatching { AiJson.parseToJsonElement(reply) }.getOrNull() as? JsonObject ?: return true
        for ((key, value) in root) {
            if (value is JsonNull) continue
            when (key) {
                "type", "title", "note", "date", "bed", "wake" ->
                    if (value !is JsonPrimitive || !value.isString) return false
                "minutes", "amountMinor" ->
                    if (value !is JsonPrimitive || value.isString || value.content.toLongOrNull() == null) return false
            }
        }
        return true
    }

    private fun validate(out: AiEntryJson, raw: String, today: LocalDate): AiResult<EntryDraft> {
        val date = if (out.date == null) {
            today
        } else {
            parseDate(out.date) ?: return bad("invalid date")
        }
        return when (out.type) {
            "goal" -> {
                val title = out.title?.trim().orEmpty()
                if (title.length !in EntryRules.GOAL_TITLE_LENGTH) return bad("goal title")
                AiResult.Ok(EntryDraft(EntryType.GOAL, title = title, raw = raw))
            }
            "focus" -> {
                val title = out.title?.trim().orEmpty()
                if (title.isEmpty() || title.length > FOCUS_TITLE_MAX) return bad("focus title")
                val minutes = out.minutes
                if (minutes == null || minutes !in EntryRules.FOCUS_MINUTES) return bad("focus minutes")
                AiResult.Ok(EntryDraft(EntryType.FOCUS, title = title, minutes = minutes, date = date, raw = raw))
            }
            "spending" -> {
                val amount = out.amountMinor
                if (amount == null || amount !in EntryRules.SPENDING_MINOR) return bad("spending amount")
                val note = out.note?.trim()?.ifEmpty { null }
                if (note != null && note.length > NOTE_MAX) return bad("spending note")
                AiResult.Ok(EntryDraft(EntryType.SPENDING, note = note, amountMinor = amount, date = date, raw = raw))
            }
            "sleep" -> {
                val minutes = out.minutes
                val bed = out.bed
                val wake = out.wake
                when {
                    bed != null || wake != null -> {
                        if (bed == null || wake == null) return bad("sleep times")
                        if (!validTime(bed) || !validTime(wake)) return bad("sleep time format")
                        val total = LocalEntries.sleepMinutes(bed, wake) ?: return bad("sleep range")
                        if (total !in EntryRules.SLEEP_MINUTES) return bad("sleep range")
                        if (minutes != null && minutes != total) return bad("sleep minutes mismatch")
                        AiResult.Ok(
                            EntryDraft(EntryType.SLEEP, minutes = total, date = date, bed = bed, wake = wake, raw = raw),
                        )
                    }
                    minutes == null || minutes !in EntryRules.SLEEP_MINUTES -> bad("sleep minutes")
                    else -> AiResult.Ok(EntryDraft(EntryType.SLEEP, minutes = minutes, date = date, raw = raw))
                }
            }
            else -> bad("unknown type")
        }
    }

    private fun bad(detail: String): AiResult.Err = AiResult.Err(AiError.BAD_RESPONSE, detail)

    private fun parseDate(text: String): LocalDate? {
        if (!DATE.matches(text)) return null
        return runCatching { LocalDate.parse(text) }.getOrNull()
    }

    private fun validTime(text: String): Boolean = TIME.matches(text)

    companion object {
        /** Entry parsing is offered only when the user turned AI on, saved a key and has no key problem. */
        fun available(settings: Settings): Boolean =
            settings.aiEnabled && settings.hasApiKey && settings.apiProblem == null

        private const val FOCUS_TITLE_MAX = 120
        private const val NOTE_MAX = 80
        private val DATE = Regex("""^\d{4}-\d{2}-\d{2}$""")
        private val TIME = Regex("""^(?:[01]\d|2[0-3]):[0-5]\d$""")

        private val SYSTEM_PROMPT = """
            Turn one short entry into one strict json object. Reply with json only, no prose, no markdown.
            Schema: {"type":"goal"|"focus"|"spending"|"sleep","title":string|null,"note":string|null,"minutes":integer|null,"amountMinor":integer|null,"date":"YYYY-MM-DD"|null,"bed":"HH:mm"|null,"wake":"HH:mm"|null}
            Rules:
            - type is required and must be goal, focus, spending or sleep.
            - goal: title (1-80 characters).
            - focus: title and minutes (1-600).
            - spending: amountMinor in minor units (1-100000000), optional note, date.
            - sleep: either minutes (60-960) or bed and wake as HH:mm; date is the wake date.
            - date uses ISO YYYY-MM-DD relative to today. Use null for fields the chosen type does not need.
        """.trimIndent()
    }
}
