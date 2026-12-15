package com.khoryz666.waypoint.domain

import java.util.Locale

/** Outcome of the local distress check before any AI call (rule 8). */
enum class CareDecision { CLEAR, DISTRESS, UNSURE }

/**
 * Local distress gate that must run before any text is sent to DeepSeek. DistressCheck pins the
 * explicit phrases; the softer unsure phrases also open the hard day screen instead of guessing.
 */
object CareGate {
    private val unsurePatterns = listOf(
        Regex("""\bcan'?t\s+(?:go\s+on|do\s+this\s+anymore|take\s+it\s+anymore)\b"""),
        Regex("""\bdon'?t\s+want\s+to\s+be\s+here\b"""),
        Regex("""\btired\s+of\s+living\b"""),
        Regex("""\bno\s+point\s+(?:in\s+living|anymore)\b"""),
        Regex("""\bbetter\s+off\s+without\s+me\b"""),
        Regex("""\bpenat\s+(?:sangat|dengan\s+hidup)\b"""),
        Regex("""\btak\s+mahu\s+teruskan\b"""),
        Regex("""撑不下去|撐不下去|活着好累|活著好累|不想存在"""),
    )

    fun decide(text: String): CareDecision {
        if (DistressCheck.matches(text)) return CareDecision.DISTRESS
        val t = text.lowercase(Locale.ROOT)
        return if (unsurePatterns.any { it.containsMatchIn(t) }) CareDecision.UNSURE else CareDecision.CLEAR
    }

    fun shouldOpenHardDay(text: String): Boolean = decide(text) != CareDecision.CLEAR

    fun allowsAi(text: String): Boolean = !shouldOpenHardDay(text)

    /**
     * Runs [call] only when the text is clear. On a match or an unsure line [onHardDay] gets the
     * text, nothing is sent, and null is returned.
     */
    suspend fun <T> guard(text: String, onHardDay: (String) -> Unit = {}, call: suspend () -> T): T? {
        if (shouldOpenHardDay(text)) {
            onHardDay(text)
            return null
        }
        return call()
    }
}

/** Alias kept for callers that name the check by its screen. */
object DistressGuard {
    fun decide(text: String): CareDecision = CareGate.decide(text)
    fun shouldOpenHardDay(text: String): Boolean = CareGate.shouldOpenHardDay(text)
    fun allowsAi(text: String): Boolean = CareGate.allowsAi(text)
    suspend fun <T> guard(text: String, onHardDay: (String) -> Unit = {}, call: suspend () -> T): T? =
        CareGate.guard(text, onHardDay, call)
}
