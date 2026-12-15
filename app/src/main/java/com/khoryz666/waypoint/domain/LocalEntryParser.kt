package com.khoryz666.waypoint.domain

import java.time.LocalDate
import java.util.Locale

/**
 * Local, offline first pass over typed text (rule 2). Deterministic and mirrored by the JS port
 * in pages/; both are tested against testdata/parser-cases.json. The fixed "now" comes from
 * [clock], never from the system clock, so tests can pin a day and time zone.
 */
class LocalEntryParser(private val clock: AppClock) {

    private data class Candidate(val type: EntryType, val entry: EntryDraft, val issues: List<String> = emptyList())

    fun parse(rawInput: String): ParseResult {
        val raw = rawInput
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ParseResult.Unparsed(raw)
        val lower = trimmed.lowercase(Locale.ROOT)
        val today = clock.today()
        var date = today
        var body = trimmed
        if (lower.startsWith("yesterday ")) {
            date = today.minusDays(1)
            body = trimmed.substringAfter(' ').trim()
        } else if (lower.startsWith("today ")) {
            body = trimmed.substringAfter(' ').trim()
        }

        val found = listOfNotNull(goal(body, raw), sleep(body, date, raw), focus(body, raw), spending(body, date, raw))
        val types = found.map { it.type }
        if (found.isEmpty()) return ParseResult.Unparsed(raw)
        if (found.size > 1) return ParseResult.Uncertain(raw, found.first().entry, types, "multiple_types")
        val only = found.first()
        return if (only.issues.isEmpty()) {
            ParseResult.Confident(raw, only.entry)
        } else {
            ParseResult.Uncertain(raw, only.entry, listOf(only.type), only.issues.first())
        }
    }

    private fun goal(text: String, raw: String): Candidate? {
        val m = Regex("""^goal\b\s*:?\s*(.*)$""", RegexOption.IGNORE_CASE).matchEntire(text) ?: return null
        val title = m.groupValues[1].trim()
        val entry = EntryDraft(type = EntryType.GOAL, title = title, raw = raw)
        val issues = buildList {
            if (title.isEmpty()) add("missing_field")
            if (title.length > EntryRules.GOAL_TITLE_LENGTH.last) add("out_of_range")
        }
        return Candidate(EntryType.GOAL, entry, issues)
    }

    private fun sleep(text: String, date: LocalDate, raw: String): Candidate? {
        val lower = text.lowercase(Locale.ROOT)
        if (!Regex("""\b(sleep|slept|sleeping|bed|bedtime|woke|wake)\b""").containsMatchIn(lower)) return null

        val range = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\s*(?:to|until|-|–)\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""", RegexOption.IGNORE_CASE)
            .find(text)
        if (range != null) {
            val bh = range.groupValues[1].toIntOrNull()
            val bm = range.groupValues[2].ifEmpty { "0" }.toIntOrNull()
            val bap = range.groupValues[3].lowercase(Locale.ROOT)
            val wh = range.groupValues[4].toIntOrNull()
            val wm = range.groupValues[5].ifEmpty { "0" }.toIntOrNull()
            val wap = range.groupValues[6].lowercase(Locale.ROOT)
            val issues = mutableListOf<String>()
            val bedMin = to24(bh, bm, bap)
            val wakeMin = to24(wh, wm, wap)
            if (bedMin == null || wakeMin == null) {
                issues.add("missing_field")
                return Candidate(EntryType.SLEEP, EntryDraft(EntryType.SLEEP, date = date, raw = raw), issues)
            }
            val total = ((wakeMin - bedMin) % 1440 + 1440) % 1440
            if (total !in EntryRules.SLEEP_MINUTES) issues.add("out_of_range")
            val entry = EntryDraft(
                type = EntryType.SLEEP,
                minutes = total,
                date = date,
                bed = hhmm(bedMin),
                wake = hhmm(wakeMin),
                raw = raw,
            )
            return Candidate(EntryType.SLEEP, entry, issues)
        }

        val totalMin = durationMinutes(text)
        if (totalMin == null) {
            return Candidate(EntryType.SLEEP, EntryDraft(EntryType.SLEEP, date = date, raw = raw), listOf("missing_field"))
        }
        val issues = if (totalMin in EntryRules.SLEEP_MINUTES) emptyList() else listOf("out_of_range")
        return Candidate(EntryType.SLEEP, EntryDraft(EntryType.SLEEP, minutes = totalMin, date = date, raw = raw), issues)
    }

    private fun focus(text: String, raw: String): Candidate? {
        val lower = text.lowercase(Locale.ROOT)
        // Sleep wording owns its duration token; a mixed sentence still yields both candidates.
        if (Regex("""\b(sleep|slept|sleeping|bed|bedtime|woke|wake)\b""").containsMatchIn(lower)) return null
        // A currency amount alone ("RM 12") is spending, not focus.
        if (Regex("""(?i)(rm|myr|usd|sgd|eur|gbp|\$|€|£)\s*\d""").containsMatchIn(text)) return null
        val token = Regex("""(?i)\b(\d+)\s*(h|hr|hrs|hour|hours|m|min|mins|minute|minutes)\b""")
        if (!token.containsMatchIn(text)) return null
        var minutes = 0
        var rest = text
        for (m in token.findAll(text)) {
            val n = m.groupValues[1].toIntOrNull() ?: 0
            val unit = m.groupValues[2].lowercase(Locale.ROOT)
            minutes += if (unit.startsWith("h")) n * 60 else n
            rest = rest.replaceFirst(m.value, " ")
        }
        rest = Regex("""(?i)\b(focused|focus|worked on|worked|spent|did|for|on|about|of)\b""").replace(rest, " ")
        val title = rest.replace(Regex("""\s+"""), " ").trim().trim(':', ',', '.', ';')
        val issues = buildList {
            if (title.isEmpty()) add("missing_field")
            if (minutes !in EntryRules.FOCUS_MINUTES) add("out_of_range")
            if (title.length > 120) add("out_of_range")
        }
        return Candidate(EntryType.FOCUS, EntryDraft(EntryType.FOCUS, title = title, minutes = minutes, raw = raw), issues)
    }

    private fun spending(text: String, date: LocalDate, raw: String): Candidate? {
        val currency = Regex("""(?i)(?:^|\s)(rm|myr|usd|sgd|eur|gbp)\s*(\d+(?:\.\d{1,2})?)|(?<!\w)(\$|€|£)\s*(\d+(?:\.\d{1,2})?)""")
        val cur = currency.find(text)
        if (cur != null) {
            val amountText = cur.groupValues[2].ifEmpty { cur.groupValues[4] }
            val minor = toMinor(amountText)
            var note = (text.removeRange(cur.range.first, cur.range.last + 1)).trim()
            note = Regex("""^(?:spent|paid|cost)\b\s*""", RegexOption.IGNORE_CASE).replace(note, "")
            note = Regex("""\bon\b\s*""", RegexOption.IGNORE_CASE).replaceFirst(note, "")
            note = note.trim().trim(',', '.', '-')
            val issues = buildList {
                if (minor == null || minor !in EntryRules.SPENDING_MINOR) add("out_of_range")
                if (note.length > 80) add("out_of_range")
            }
            return Candidate(
                EntryType.SPENDING,
                EntryDraft(EntryType.SPENDING, note = note.ifEmpty { null }, amountMinor = minor, date = date, raw = raw),
                issues,
            )
        }
        val signed = Regex("""^-\s*(\d+(?:\.\d{1,2})?)(?:\s+(.*))?$""").matchEntire(text)
        if (signed != null) {
            val minor = toMinor(signed.groupValues[1])
            val note = signed.groupValues[2].trim().ifEmpty { null }
            val issues = if (minor == null || minor !in EntryRules.SPENDING_MINOR) listOf("out_of_range") else emptyList()
            return Candidate(EntryType.SPENDING, EntryDraft(EntryType.SPENDING, note = note, amountMinor = minor, date = date, raw = raw), issues)
        }
        val bare = Regex("""^([A-Za-z][A-Za-z\s]*?)\s+(\d+(?:\.\d{1,2})?)$""").matchEntire(text)
        if (bare != null) {
            val minor = toMinor(bare.groupValues[2])
            val note = bare.groupValues[1].trim().ifEmpty { null }
            val issues = buildList {
                add("amount_without_currency")
                if (minor == null || minor !in EntryRules.SPENDING_MINOR) add("out_of_range")
            }
            return Candidate(EntryType.SPENDING, EntryDraft(EntryType.SPENDING, note = note, amountMinor = minor, date = date, raw = raw), issues)
        }
        return null
    }

    private fun durationMinutes(text: String): Int? {
        val hm = Regex("""(?i)\b(\d+)\s*h(?:rs?|ours?)?\s*(?:(\d+)\s*m(?:ins?|inutes?)?)?""").find(text)
        val monly = Regex("""(?i)\b(\d+)\s*m(?:ins?|inutes?)?\b""").find(text)
        if (hm != null) {
            val h = hm.groupValues[1].toIntOrNull() ?: return null
            val m = hm.groupValues[2].ifEmpty { "0" }.toIntOrNull() ?: 0
            return h * 60 + m
        }
        return monly?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun to24(hour: Int?, minute: Int?, ap: String): Int? {
        if (hour == null || minute == null || minute !in 0..59) return null
        if (ap == "am" || ap == "pm") {
            if (hour !in 1..12) return null
            var h = hour % 12
            if (ap == "pm") h += 12
            return h * 60 + minute
        }
        if (hour !in 0..23) return null
        return hour * 60 + minute
    }

    private fun hhmm(total: Int) = "%02d:%02d".format(total / 60, total % 60)

    private fun toMinor(text: String): Long? {
        val parts = text.split('.')
        val whole = parts[0].toLongOrNull() ?: return null
        val cents = when (parts.size) {
            1 -> 0L
            2 -> parts[1].padEnd(2, '0').toLongOrNull() ?: return null
            else -> return null
        }
        return whole * 100 + cents
    }
}
