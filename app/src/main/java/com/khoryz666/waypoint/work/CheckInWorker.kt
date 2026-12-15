package com.khoryz666.waypoint.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.appContainer
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.AppClock
import com.khoryz666.waypoint.domain.CareRepository
import com.khoryz666.waypoint.domain.CheckInPolicy
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.NudgePolicy
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** Schedules the once-a-day evening check-in at the user's chosen time. */
object CheckInScheduler {
    const val WORK_NAME = "evening-check-in"

    suspend fun scheduleAll(context: Context, c: AppContainer) {
        val s = c.settings.current()
        val wm = WorkManager.getInstance(context)
        if (!s.onboarded || !NudgePolicy.checkInEnabled(s.nudges)) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val now = c.clock.now()
        val next = CheckInPolicy.nextCheckInAt(s.nudges.checkInTime, now, c.clock, s.lastCheckInDate)
        wm.enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<CheckInWorker>()
                .setInitialDelay((next - now).coerceAtLeast(0), TimeUnit.MILLISECONDS)
                .build(),
        )
    }
}

/** Shared runner so tests can prove silence on a done step without WorkManager. */
class CheckInRunner(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val clock: AppClock,
    private val notify: suspend (TrackUnit, LocalTime, Lang) -> Unit,
) {
    suspend fun run(): Boolean {
        val s = settings.current()
        if (!s.onboarded || !NudgePolicy.checkInEnabled(s.nudges)) return false
        val today = clock.today()
        if (s.lastCheckInDate == today) return false
        val goal = db.tracks().active().firstOrNull() ?: return false
        val units = db.units().forTrack(goal.id)
        val step = CheckInPolicy.openTodayStep(units, today, clock::dateOf) ?: return false
        notify(step, s.nudges.checkInTime, s.profile.language)
        settings.update { it.copy(lastCheckInDate = today) }
        return true
    }
}

/** Fires the evening check-in only when today's step is still open, then arms tomorrow. */
class CheckInWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.appContainer
        runCatching {
            CheckInRunner(c.db, c.settings, c.clock) { step, _, lang ->
                CheckInNotifications.post(
                    context = applicationContext,
                    title = lang.t("Five minutes?", "五分钟？"),
                    stepTitle = step.title,
                    stepId = step.id,
                    lang = lang,
                )
            }.run()
        }
        runCatching { CheckInScheduler.scheduleAll(applicationContext, c) }
        return Result.success()
    }
}

/** Small entry point for MainActivity notification actions (Tomorrow moves the step). */
object CheckInActions {
    suspend fun moveToTomorrow(c: AppContainer, stepId: Long): Boolean =
        CareRepository(c.db, c.settings, c.clock).moveStepToTomorrow(stepId)
}
