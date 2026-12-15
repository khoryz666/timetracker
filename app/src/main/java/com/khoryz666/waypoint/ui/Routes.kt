package com.khoryz666.waypoint.ui

/** Every destination in the upgraded navigation graph. Shared so screens and the twin match. */
object Routes {
    const val TODAY = "today"
    const val ROUTE = "route"
    const val LOG = "log"
    const val COACH = "coach"
    const val LIFE = "life"

    const val WELCOME = "welcome"
    const val FIND_GOAL = "findGoal"
    const val FIRST_STEPS = "firstSteps"
    const val FOCUS = "focus/{stepId}"
    const val PROOF = "proof/{stepId}"
    const val REVIEW = "review"
    const val PAUSE = "pause"
    const val HARD_DAY = "hardDay"
    const val NUDGES = "nudges"
    const val PRIVACY = "privacy"
    const val SETTINGS = "settings"
    const val AI_SETTINGS = "aiSettings"
    const val BACKUP = "backup"
    const val GOAL = "goal/{goalId}"
    const val RECALLS = "recalls"
    const val SLEEP_HISTORY = "sleepHistory"
    const val SPENDING_HISTORY = "spendingHistory"
    const val DATA_MANAGE = "dataManage"
    const val LEGACY_SETTINGS = "settingsLegacy"
    const val LEGACY_DAILY_TARGET = "dailyTarget"

    fun focus(stepId: Long) = "focus/$stepId"
    fun proof(stepId: Long) = "proof/$stepId"
    fun goal(goalId: Long) = "goal/$goalId"
}
