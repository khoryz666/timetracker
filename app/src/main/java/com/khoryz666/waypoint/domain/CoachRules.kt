package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.data.TrackUnit
import java.time.DayOfWeek
import java.time.LocalDate

/** Fixed questions the on-device coach can answer without AI (09-Coach, AI off). */
enum class CoachQuestion { ON_TRACK, WHAT_GOT_IN_WAY, WHAT_TO_CHANGE }

enum class SuggestionKind { MAKE_SMALLER, MOVE_STEP, SPARE_DAY }

/** Typed in-app step changes the user confirms with "Add it". */
sealed interface CoachAction {
    data class MakeSmaller(val stepId: Long) : CoachAction
    data class MoveStep(val stepId: Long, val to: LocalDate) : CoachAction
    data class SpareDay(val date: LocalDate) : CoachAction
}

data class CoachSuggestion(
    val kind: SuggestionKind,
    val text: String,
    val action: CoachAction,
) {
    /** Stored in coach_messages.text with a hidden prefix so reload can still apply it. */
    fun encoded(): String = when (val a = action) {
        is CoachAction.MakeSmaller -> "${kind.name}|${a.stepId}|$text"
        is CoachAction.MoveStep -> "${kind.name}|${a.stepId}|${a.to}|$text"
        is CoachAction.SpareDay -> "${kind.name}|${a.date}|$text"
    }

    companion object {
        fun decode(stored: String): Pair<SuggestionKind?, String> {
            val parts = stored.split('|', limit = 2)
            val kind = parts.firstOrNull()?.let { runCatching { SuggestionKind.valueOf(it) }.getOrNull() }
            if (kind == null) return null to stored
            val rest = parts.getOrElse(1) { "" }
            val text = when (kind) {
                SuggestionKind.MAKE_SMALLER -> rest.substringAfter('|', rest)
                SuggestionKind.MOVE_STEP -> rest.substringAfter('|').substringAfter('|', rest)
                SuggestionKind.SPARE_DAY -> rest.substringAfter('|', rest)
            }
            return kind to text
        }
    }
}

/** A local coach turn: honest answer first, evidence, then at most one typed change. */
data class CoachReply(
    val headline: String,
    val body: List<String>,
    val refs: List<Long>,
    val suggestion: CoachSuggestion?,
) {
    /** Stored in CoachMessage.text: headline on the first line, then evidence paragraphs. */
    fun asText(): String = (listOf(headline) + body).joinToString("\n")
}

/** True when Room has too little to judge a week. */
fun tooThinForCoach(summary: RoomSummary): Boolean {
    val noGoalActivity = summary.stepsPlanned == 0 && summary.rows.none { it.status == "done" }
    val noLogs = summary.logIds.isEmpty() || summary.entries == 0
    return noLogs || (summary.entries < 2 && summary.focusMin == 0 && summary.sleepNights == 0) ||
        (noGoalActivity && summary.focusMin == 0 && summary.sleepNights == 0)
}

private val prohibitedAdvice = listOf(
    Regex("""\b(medical|doctor|diagnos\w*|medication|medicine|dosage|symptom\w*|therapy|therapist|depress\w*|anxiety|mental health)\b"""),
    Regex("""\b(legal|lawyer|attorney|sue|lawsuit|court|contract|visa|immigration)\b"""),
    Regex("""\b(invest\w*|investment|stock|stocks|share|shares|bond|crypto|bitcoin|etf|mutual fund|portfolio|trade|trading)\b"""),
    Regex("""医疗|医生|诊断|药物|吃药|症状|心理|抑郁|焦虑|法律|律师|起诉|合同|签证|投资|股票|基金|加密货币|比特币|理财"""),
)

/** Rule 7: no medical, legal or investment advice. */
fun asksProhibitedAdvice(text: String?): Boolean {
    val t = text?.lowercase()?.trim().orEmpty()
    if (t.isEmpty()) return false
    return prohibitedAdvice.any { it.containsMatchIn(t) }
}

/** Rule 7: the honest answer should not cave when the user asks for reassurance the log lacks. */
fun wantsVerdict(text: String?): Boolean {
    val t = text?.lowercase().orEmpty()
    return Regex("""\b(on track|right\?|doing (well|ok|okay)|good week|on pace|ok\?|okay\?)\b""").containsMatchIn(t) ||
        t.contains("跟上了吗") || t.contains("还好吗") || t.contains("算好吗") || t.contains("对吗")
}

/** Picks one typed step change and avoids repeating a point the user already disagreed with. */
fun generateCoachSuggestion(
    summary: RoomSummary,
    openUnits: List<TrackUnit>,
    currentStep: TrackUnit?,
    today: LocalDate,
    lang: Lang,
    disagreed: Set<SuggestionKind> = emptySet(),
): CoachSuggestion? {
    val missed = summary.rows.any { it.status == "missed" }
    val saturday = (0L..6L).map { summary.from.plusDays(it) }.firstOrNull { it.dayOfWeek == DayOfWeek.SATURDAY }
    val candidates = buildList {
        if (missed && saturday != null && !saturday.isBefore(today) &&
            openUnits.any { it.scheduledFor == saturday && !isStepDone(it) }
        ) {
            add(
                CoachSuggestion(
                    kind = SuggestionKind.SPARE_DAY,
                    text = lang.t("Keep Saturday as a spare day.", "把周六留作空档。"),
                    action = CoachAction.SpareDay(saturday),
                ),
            )
        }
        val overdue = openUnits.filter { !isStepDone(it) && it.scheduledFor != null && it.scheduledFor.isBefore(today) }
            .minByOrNull { it.order }
        if (overdue != null) {
            add(
                CoachSuggestion(
                    kind = SuggestionKind.MOVE_STEP,
                    text = lang.t("Move \"${overdue.title}\" to today.", "把“${overdue.title}”移到今天。"),
                    action = CoachAction.MoveStep(overdue.id, today),
                ),
            )
        }
        if (currentStep != null && !isStepDone(currentStep)) {
            add(
                CoachSuggestion(
                    kind = SuggestionKind.MAKE_SMALLER,
                    text = lang.t("Make \"${currentStep.title}\" smaller.", "把“${currentStep.title}”拆小。"),
                    action = CoachAction.MakeSmaller(currentStep.id),
                ),
            )
        }
    }
    return candidates.firstOrNull { it.kind !in disagreed }
}

/** Fixed-rule local coach reply: honest answer, evidence, one change; praise only with a log row. */
fun localCoachReply(
    summary: RoomSummary,
    lang: Lang,
    question: CoachQuestion? = null,
    userText: String? = null,
    openUnits: List<TrackUnit> = emptyList(),
    currentStep: TrackUnit? = null,
    today: LocalDate,
    disagreed: Set<SuggestionKind> = emptySet(),
): CoachReply {
    if (asksProhibitedAdvice(userText)) {
        return CoachReply(
            headline = lang.t("I can't help with that.", "这个我帮不了。"),
            body = listOf(lang.t("I can't give medical, legal or investment advice.", "我不能给医疗、法律或投资建议。")),
            refs = emptyList(),
            suggestion = null,
        )
    }
    if (tooThinForCoach(summary)) {
        val count = summary.entries
        val detail = if (count > 0) lang.t("Only $count log entry this week.", "本周只有 $count 条记录。") else thinDataMessage(lang)
        return CoachReply(
            headline = lang.t("Too little to judge.", "还看不清。"),
            body = listOf(detail),
            refs = summary.logIds,
            suggestion = null,
        )
    }

    val behind = summary.stepsPlanned > 0 && summary.stepsDone < summary.stepsPlanned
    val intentAsksVerdict = question == CoachQuestion.ON_TRACK || wantsVerdict(userText)
    val headline = when {
        behind -> lang.t("Not quite.", "还不算。")
        intentAsksVerdict && summary.stepsPlanned > 0 -> lang.t("Yes.", "是的。")
        summary.stepsPlanned > 0 -> lang.t("On track.", "跟上了。")
        else -> lang.t("This week.", "这周。")
    }

    val backedByLog = summary.logIds.isNotEmpty() && summary.entries > 0
    val body = mutableListOf<String>()
    if (backedByLog && summary.stepsDone > 0) {
        body += lang.t("${summary.stepsDone} steps done is real work.", "完成 ${summary.stepsDone} 步是实实在在的进展。")
    }
    val evidence = buildString {
        append(lang.t(
            "You finished ${summary.stepsDone} of ${summary.stepsPlanned} steps",
            "你完成了 ${summary.stepsPlanned} 步中的 ${summary.stepsDone} 步",
        ))
        if (summary.focusMin > 0) append(lang.t(", ${formatMinutes(summary.focusMin.toLong(), lang)} focus", "，专注 ${formatMinutes(summary.focusMin.toLong(), lang)}"))
        summary.sleepAvgMin?.let { append(lang.t(", sleep averaged ${formatMinutes(it.toLong(), lang)}", "，平均睡眠 ${formatMinutes(it.toLong(), lang)}")) }
        append(if (behind) lang.t(". At that pace the plan finishes late.", "。照这个速度计划会延后。") else ".")
    }
    body += evidence
    val missed = summary.rows.firstOrNull { it.status == "missed" }
    if (missed != null) {
        val day = longWeekday(missed.date, lang)
        val shortNight = missed.sleepMin != null && missed.sleepMin < 420
        body += if (shortNight) lang.t("You missed $day after a short night.", "你在 $day 没做完，前一晚睡得少。")
        else lang.t("You missed $day.", "你在 $day 没做完。")
    } else if (behind) {
        val open = summary.stepsPlanned - summary.stepsDone
        body += lang.t("$open planned ${if (open == 1) "step is" else "steps are"} still open.", "还有 $open 个计划步骤没做。")
    }

    return CoachReply(
        headline = headline,
        body = body,
        refs = summary.logIds,
        suggestion = generateCoachSuggestion(summary, openUnits, currentStep, today, lang, disagreed),
    )
}
