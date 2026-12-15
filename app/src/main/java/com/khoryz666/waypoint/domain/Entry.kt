package com.khoryz666.waypoint.domain

/** The four kinds of entry a person can log (rule 2, wireframe 05-Log). */
enum class EntryType { GOAL, FOCUS, SPENDING, SLEEP }

/**
 * One editable entry on the confirm card. Fields are shared across types and only the ones
 * relevant to [type] are filled. Money is in minor units of the profile currency.
 */
data class EntryDraft(
    val type: EntryType,
    val title: String? = null,
    val note: String? = null,
    val minutes: Int? = null,
    val amountMinor: Long? = null,
    val date: java.time.LocalDate? = null,
    val bed: String? = null,
    val wake: String? = null,
    val raw: String = "",
)

/** What the local parser concluded about one piece of typed text (rule 2). */
sealed interface ParseResult {
    val raw: String

    data class Confident(override val raw: String, val entry: EntryDraft) : ParseResult
    data class Uncertain(
        override val raw: String,
        val entry: EntryDraft,
        val candidates: List<EntryType>,
        val reason: String,
    ) : ParseResult
    data class Unparsed(override val raw: String, val candidates: List<EntryType> = emptyList()) : ParseResult
}

/** Range rules shared by the local parser, the confirm card and the AI validator. */
object EntryRules {
    val FOCUS_MINUTES = 1..600
    val SLEEP_MINUTES = 60..960
    val GOAL_TITLE_LENGTH = 1..80
    val SPENDING_MINOR = 1L..100_000_000L
}
