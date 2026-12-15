package com.khoryz666.waypoint.domain

import com.khoryz666.waypoint.data.Nudges

/**
 * One place mapping each 14-Nudges switch to the nudge it controls (rule 9). A false switch
 * removes the cue, prompt or notification instead of only hiding a label.
 */
object NudgePolicy {
    /** 08 Route: "Make today smaller" split button. */
    fun makeSmallerEnabled(nudges: Nudges): Boolean = nudges.smallSteps

    /** Today and step screens: after/place cue such as "After dinner, at the desk". */
    fun afterPlaceCue(nudges: Nudges, after: String, place: String): String? {
        if (!nudges.setTimePlace) return null
        return listOf(after.trim(), place.trim()).filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { null }
    }

    /** Step editing prompts for when and where, hidden when the switch is off. */
    fun timePlacePrompt(nudges: Nudges, after: String, place: String, lang: Lang): String? {
        if (!nudges.setTimePlace) return null
        val cue = afterPlaceCue(nudges, after, place)
        return cue ?: lang.t("After what? Where?", "在什么之后？在哪里？")
    }

    /** Evening check-in notification and its scheduler. */
    fun checkInEnabled(nudges: Nudges): Boolean = nudges.eveningCheckIn

    /** 07 Proof: proof prompt/editor on the finished step. */
    fun proofPromptEnabled(nudges: Nudges): Boolean = nudges.proofOfWork

    /** The step's "done when" line used as the proof prompt, or null when the switch is off. */
    fun proofPrompt(nudges: Nudges, proof: String): String? =
        if (!nudges.proofOfWork) null else proof.trim().takeIf { it.isNotEmpty() }
}
