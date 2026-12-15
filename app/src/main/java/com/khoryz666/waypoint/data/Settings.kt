package com.khoryz666.waypoint.data

import com.khoryz666.waypoint.domain.DEFAULT_PRICES
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.ModelPrice
import com.khoryz666.waypoint.domain.SavingsGoal
import com.khoryz666.waypoint.domain.SleepTargets
import com.khoryz666.waypoint.domain.WakingHours
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Who the user is, from onboarding (spec 5.0). Every field is editable in settings. */
data class UserProfile(
    val displayName: String? = null,
    val language: Lang = Lang.EN,
    val timezoneOverride: ZoneId? = null,
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    val currency: String = "USD",
    val sleep: SleepTargets = SleepTargets(),
    val sleepAppHint: String? = null,
    val savings: SavingsGoal? = null,
    val savingsName: String? = null,
    /** Optional monthly spending cap in minor units, shown on 13-Life. */
    val monthlySpendingMinor: Long? = null,
)

/** Why the API queue is paused (spec 8.1): a 401 or a 402 from DeepSeek. */
enum class ApiProblem { KEY_INVALID, NO_BALANCE }

/** Nudge switches shown on 14-Nudges. Each one really turns its nudge off. */
data class Nudges(
    val smallSteps: Boolean = true,
    val setTimePlace: Boolean = true,
    val eveningCheckIn: Boolean = true,
    val proofOfWork: Boolean = true,
    val checkInTime: LocalTime = LocalTime.of(21, 0),
)

data class Settings(
    val onboarded: Boolean = false,
    val profile: UserProfile = UserProfile(),
    val hasApiKey: Boolean = false,
    val apiKeyHint: String? = null,
    val fastModel: String = "deepseek-flash",
    val reviewModel: String = "deepseek-v4-pro",
    val prices: Map<String, ModelPrice> = DEFAULT_PRICES,
    val monthlyBudgetCny: Double = 50.0,
    val apiProblem: ApiProblem? = null,
    val hasGithubToken: Boolean = false,
    val githubTokenHint: String? = null,
    val githubLogin: String? = null,
    val dailyCloseTime: LocalTime = LocalTime.of(22, 30),
    val weeklyReviewDay: DayOfWeek = DayOfWeek.SUNDAY,
    val weeklyReviewTime: LocalTime = LocalTime.of(20, 0),
    val waking: WakingHours = WakingHours(),
    val readingRecall: Boolean = false,
    /** "Tomorrow's most important thing" from the daily close, shown on Today on [tomorrowTopDate]. */
    val tomorrowTop: String? = null,
    val tomorrowTopDate: LocalDate? = null,
    val lastNudgeAt: Long? = null,
    val backup: BackupState = BackupState(),
    val nudges: Nudges = Nudges(),
    /** AI is off until the user turns it on and confirms they are 18+ or have a guardian's agreement. */
    val aiEnabled: Boolean = false,
    val aiAgeConfirmed: Boolean = false,
    val trustedContactName: String? = null,
    val trustedContactNumber: String? = null,
    /** Last day the evening check-in fired, so it runs at most once a day. */
    val lastCheckInDate: LocalDate? = null,
)

data class BackupState(
    val account: String? = null,
    val hasKey: Boolean = false,
    val lastSuccessAt: Long? = null,
    val lastAttemptAt: Long? = null,
    val lastError: String? = null,
    val needsAuthorization: Boolean = false,
    val passphraseWarningShown: Boolean = false,
)
