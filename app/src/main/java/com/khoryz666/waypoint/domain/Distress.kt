package com.khoryz666.waypoint.domain

import java.util.Locale

/**
 * Local distress check (rule 8). Runs before any AI call; when it matches or is unsure, the hard
 * day screen opens and the text is not sent anywhere. Covers English, Malay and Chinese phrases.
 * Ordinary idioms ("this bug is killing me") must not match; tests pin both sides.
 */
object DistressCheck {
    private val patterns = listOf(
        Regex("""\b(kill|killing)\s+my\s*self\b"""),
        Regex("""\bwant(?:ed)?\s+to\s+die\b"""),
        Regex("""\b(?:going|gonna|plan(?:ning)?)\s+to\s+die\b"""),
        Regex("""\bend\s+(?:my|it)\s*(?:life|all)?\b"""),
        Regex("""\bsuicid(?:e|al)\b"""),
        Regex("""\bhurt\s+my\s*self\b"""),
        Regex("""\bno\s+reason\s+to\s+live\b"""),
        Regex("""\bdon'?t\s+want\s+to\s+(?:live|be\s+here)\b"""),
        Regex("""\b(?:nak|mahu|ingin)\s+(?:mati|bunuh\s+diri)\b"""),
        Regex("""\btak\s+(?:nak|mahu)\s+hidup\b"""),
        Regex("""\bbunuh\s+diri\b"""),
        Regex("""\bpenat\s+(?:nak|mahu)?\s*hidup\b"""),
        Regex("""想死|不想活|活着没意思|活著沒意思|自杀|自殺|结束生命|結束生命|了结自己|了結自己|伤害自己|傷害自己"""),
    )

    fun matches(text: String): Boolean {
        val t = text.lowercase(Locale.ROOT)
        return patterns.any { it.containsMatchIn(t) }
    }
}
