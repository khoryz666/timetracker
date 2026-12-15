package com.khoryz666.waypoint

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.InvalidationTracker
import com.khoryz666.waypoint.backup.BackupManager
import com.khoryz666.waypoint.backup.DriveClient
import com.khoryz666.waypoint.backup.GoogleAuth
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.DayType
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.work.BackupWorker
import com.khoryz666.waypoint.data.SecretStore
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.data.StatsRepository
import com.khoryz666.waypoint.data.ReviewRepository
import com.khoryz666.waypoint.data.TrackRepository
import com.khoryz666.waypoint.domain.AppClock
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.Structured
import com.khoryz666.waypoint.ingest.FeedbackEngine
import com.khoryz666.waypoint.ingest.ImageStore
import com.khoryz666.waypoint.llm.ContextBuilder
import com.khoryz666.waypoint.llm.DeepSeekAiClient
import com.khoryz666.waypoint.llm.DeepSeekClient
import com.khoryz666.waypoint.llm.LlmService
import com.khoryz666.waypoint.llm.PromptBuilder
import com.khoryz666.waypoint.timer.Notifications
import com.khoryz666.waypoint.timer.Tracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.ZoneId

private val Context.settingsDataStore by preferencesDataStore("settings")

/** A route request raised by a notification intent, consumed by the navigation graph. */
data class PendingRoute(val route: String, val arg: Long? = null)

/**
 * The device clock. Day boundaries use the profile's time zone override when set, otherwise the
 * device's current zone (spec 10.1: timestamps are UTC instants; boundaries follow the zone).
 */
class DeviceClock : AppClock {
    @Volatile var zoneOverride: ZoneId? = null
    override fun now(): Long = System.currentTimeMillis()
    override fun zone(): ZoneId = zoneOverride ?: ZoneId.systemDefault()
}

/** The app's long-lived objects, created on first use. The only place dependencies are wired (spec 2). */
class AppContainer(context: Context) {
    private val app = context.applicationContext
    val appContext: Context get() = app

    /** Outlives screens: follow-up LLM calls and background work started from the UI. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val clock = DeviceClock()
    val db by lazy { AppDatabase.build(app) }
    val settings by lazy { SettingsStore(app.settingsDataStore, SecretStore()) }

    /** The profile language, read synchronously by notifications. */
    @Volatile var lang: Lang = Lang.EN
        private set

    val prompts by lazy { PromptBuilder { name -> app.assets.open("prompts/$name.md").bufferedReader().use { it.readText() } } }
    val contextBuilder by lazy { ContextBuilder(prompts, clock) }
    val deepSeek by lazy { DeepSeekClient({ settings.apiKey() }) }
    val llm by lazy { LlmService(deepSeek, prompts, settings, db.usage(), clock) }
    val ai by lazy { DeepSeekAiClient(deepSeek, settings) }

    val tracks by lazy { TrackRepository(db, clock) }
    val stats by lazy { StatsRepository(db, settings, clock) }
    val reviews by lazy { ReviewRepository(db, settings, llm, clock) }
    val images by lazy { ImageStore(app) }
    val feedback by lazy { FeedbackEngine(db, llm, contextBuilder, settings, clock) }

    val googleAuth by lazy { GoogleAuth(app) }
    val backup by lazy { BackupManager(db, DriveClient(), settings, clock, BuildConfig.VERSION_NAME) }

    /** Shared text, screenshots or a "What did you do?" tap waiting for the input box. */
    val inbox = kotlinx.coroutines.flow.MutableStateFlow<com.khoryz666.waypoint.ingest.Inbox?>(null)
    val pendingRoute = MutableStateFlow<PendingRoute?>(null)

    val notifications by lazy { Notifications(app) { lang } }
    val tracker by lazy { Tracker(db, clock, notifications) }

    init {
        // Seed the zone and language before anything reads them, then follow changes.
        runBlocking { settings.settings.first() }.let { s -> clock.zoneOverride = s.profile.timezoneOverride; lang = s.profile.language }
        // Every write pushes the debounced backup 10 minutes out (spec 9.3), once a passphrase exists.
        db.invalidationTracker.addObserver(object : InvalidationTracker.Observer(arrayOf("tracks", "units", "logs", "sessions", "sleep_records", "balance_events", "reviews", "day_types", "review_questions")) {
            override fun onInvalidated(tables: Set<String>) {
                scope.launch { if (settings.current().backup.hasKey) BackupWorker.afterWrite(app) }
            }
        })
        scope.launch {
            settings.settings.collect { s ->
                clock.zoneOverride = s.profile.timezoneOverride
                lang = s.profile.language
            }
        }
    }

    /** (Re)arms every periodic and scheduled job; safe to call repeatedly. */
    fun scheduleWork() {
        BackupWorker.scheduleDaily(app)
        // Cancel retired jobs left by earlier versions.
        val wm = androidx.work.WorkManager.getInstance(app)
        (listOf("DAILY_CLOSE", "SLEEP", "WEEKLY_REVIEW", "LATE_REVIEW", "MONTHLY_REVIEW", "YEARLY_REVIEW").map { "reminder-$it" } +
            listOf("parse-queue", "commit-sync-now", "commit-sync")).forEach { wm.cancelUniqueWork(it) }
        // The evening check-in is the only timed nudge; every nudge lives on 14-Nudges (rule 9).
        scope.launch { com.khoryz666.waypoint.work.CheckInScheduler.scheduleAll(app, this@AppContainer) }
    }
}
