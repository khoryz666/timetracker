package com.khoryz666.waypoint.llm

import com.khoryz666.waypoint.domain.RoomSummary
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.math.floor

/** Strict JSON decoder for AI replies: no prose, no unknown fields, no wrong types (rule 3). */
val AiJson = Json {
    ignoreUnknownKeys = false
    isLenient = false
    coerceInputValues = false
}

/** Decodes one JSON object reply against [serializer]; anything else is [AiError.BAD_RESPONSE]. */
fun <T> parseAiJson(reply: String, serializer: KSerializer<T>, json: Json = AiJson): AiResult<T> {
    val text = reply.trim()
    if (text.isEmpty()) return AiResult.Err(AiError.BAD_RESPONSE, "empty reply")
    if (!text.startsWith("{")) return AiResult.Err(AiError.BAD_RESPONSE, "reply is not a json object")
    return try {
        AiResult.Ok(json.decodeFromString(serializer, text))
    } catch (e: SerializationException) {
        AiResult.Err(AiError.BAD_RESPONSE, e.message)
    } catch (e: IllegalArgumentException) {
        AiResult.Err(AiError.BAD_RESPONSE, e.message)
    }
}

fun <T> AiResult<String>.decodeAiJson(serializer: KSerializer<T>, json: Json = AiJson): AiResult<T> = when (this) {
    is AiResult.Ok -> parseAiJson(value, serializer, json)
    is AiResult.Err -> this
}

private val NUMBER = Regex("""\d+(?:[.,]\d+)*""")

/** Numbers in [text] that are not in [summary]'s [RoomSummary.numbers], as written (rule 3). */
fun inventedNumbers(text: String, summary: RoomSummary): Set<String> {
    val allowed = summary.numbers()
    return NUMBER.findAll(text).mapNotNull { match ->
        val normalized = match.value.replace(",", "")
        val whole = normalized.toIntOrNull()
        when {
            whole != null -> if (whole in allowed) null else whole.toString()
            else -> {
                val decimal = normalized.toDoubleOrNull()
                if (decimal == null || decimal != floor(decimal) || decimal.toInt() !in allowed) normalized else null
            }
        }
    }.toSet()
}

/** Rejects AI prose that quotes a number absent from the RoomSummary that was sent. */
fun checkRoomNumbers(prose: String, summary: RoomSummary): AiResult<String> {
    val invented = inventedNumbers(prose, summary)
    return if (invented.isEmpty()) AiResult.Ok(prose)
    else AiResult.Err(AiError.BAD_RESPONSE, "numbers not in summary: ${invented.sorted().joinToString()}")
}

fun AiResult<String>.checkRoomNumbers(summary: RoomSummary): AiResult<String> = when (this) {
    is AiResult.Ok -> checkRoomNumbers(value, summary)
    is AiResult.Err -> this
}
