package com.khoryz666.waypoint.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.BalanceEvent
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.Session
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.data.SleepRecord
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.BalanceKind
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.TrackStatus
import com.khoryz666.waypoint.domain.UnitStatus
import com.khoryz666.waypoint.domain.formatMoney
import com.khoryz666.waypoint.ui.log.displayLabel
import com.khoryz666.waypoint.ui.log.formatSpacedDuration
import com.khoryz666.waypoint.ui.log.formatSpacedMinutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class TodayStepView(
    val stepId: Long,
    val goalTitle: String,
    val title: String,
    val proof: String,
    val minutes: Int?,
    val cue: String?,
    val index: Int,
    val total: Int,
    val isTomorrow: Boolean,
)

data class TodayLogged(val label: String, val value: String, val labelRes: Int? = null, val valueRes: Int? = null)

data class TodayHomeState(
    val loading: Boolean = true,
    val error: Boolean = false,
    val date: LocalDate? = null,
    val goalTitle: String? = null,
    val goalId: Long? = null,
    val step: TodayStepView? = null,
    val doneToday: TodayStepView? = null,
    val noGoal: Boolean = false,
    val needsFirstStep: Boolean = false,
    val allDone: Boolean = false,
    val logged: List<TodayLogged> = emptyList(),
)

/** 04 Today: one next step from Room, the log field, and today's real entries. No streak. */
class TodayHomeViewModel(private val c: AppContainer) : ViewModel() {

    private data class Base(
        val settings: Settings,
        val tracks: List<Track>,
        val units: List<TrackUnit>,
        val sleep: List<SleepRecord>,
        val balance: List<BalanceEvent>,
    )

    private val day = c.clock.ticks(60_000).map { c.clock.today() }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<TodayHomeState> = day.flatMapLatest { date ->
        val range = c.clock.bounds(date, date.plusDays(1))
        val base = combine(
            c.settings.settings,
            c.db.tracks().observeAll(),
            c.db.units().observeAll(),
            c.db.sleep().observeBetween(date, date.plusDays(1)),
            c.db.balance().observeAll(),
        ) { s, tracks, units, sleep, balance -> Base(s, tracks, units, sleep, balance) }
        combine(
            base,
            c.db.sessions().observeEndingIn(range.start, range.end),
            c.db.logs().observeConfirmedIn(range.start, range.end),
            c.clock.ticks(1_000),
        ) { b, sessions, logs, now ->
            build(date, b, sessions, logs, now)
        }
    }.catch { emit(TodayHomeState(loading = false, error = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayHomeState())

    private fun build(date: LocalDate, b: Base, sessions: List<Session>, logs: List<LogEntry>, now: Long): TodayHomeState {
        val s = b.settings
        val lang = s.profile.language
        val active = b.tracks.filter { it.status == TrackStatus.ACTIVE }.sortedBy { it.createdAt }
        val goal = active.firstOrNull()
        val units = goal?.let { g -> b.units.filter { it.trackId == g.id }.sortedBy { it.order } }.orEmpty()
        val setTimePlace = s.nudges.setTimePlace

        fun view(unit: TrackUnit): TodayStepView = TodayStepView(
            stepId = unit.id,
            goalTitle = goal?.title.orEmpty(),
            title = unit.title,
            proof = unit.proof,
            minutes = unit.minutes,
            cue = if (setTimePlace) listOf(unit.after.trim(), unit.place.trim()).filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { null } else null,
            index = units.indexOfFirst { it.id == unit.id } + 1,
            total = units.size,
            isTomorrow = unit.scheduledFor == date.plusDays(1),
        )

        val doneTodayUnit = units.firstOrNull { it.status == UnitStatus.DONE && (it.scheduledFor == date || it.doneAt?.let { d -> c.clock.dateOf(d) == date } == true) }
        val open = units.filter { it.status != UnitStatus.DONE }
        val nextUnit = open.firstOrNull { it.scheduledFor == null || !it.scheduledFor.isAfter(date) } ?: open.firstOrNull()
        val doneToday = doneTodayUnit?.let(::view)
        val step = nextUnit?.let { u ->
            view(u).let { v -> if (doneTodayUnit != null && u.id == nextUnit?.id && !v.isTomorrow) v.copy(isTomorrow = true) else v }
        }

        val logged = buildList {
            b.sleep.filter { it.date == date }.forEach {
                add(Triple(c.clock.startOf(date), 0, TodayLogged("", formatSpacedMinutes(it.totalMin.toLong(), lang), labelRes = R.string.a_today_sleep)))
            }
            b.balance.filter { it.kind == BalanceKind.DELTA && it.amount < 0 && c.clock.dateOf(it.occurredAt) == date }.forEach {
                val note = displayLabel(it.note)
                add(Triple(it.occurredAt, 1, TodayLogged(note.orEmpty(), formatMoney(-it.amount, s.profile.currency), labelRes = if (note == null) R.string.a_today_spending else null)))
            }
            sessions.filter { c.clock.dateOf(it.endOrNow(now)) == date }.forEach { session ->
                val title = b.tracks.find { it.id == session.trackId }?.title
                add(Triple(session.endOrNow(now), 2, TodayLogged(title.orEmpty(), formatSpacedDuration(session.durationMs(now), lang), labelRes = if (title == null) R.string.a_today_focus else null)))
            }
            b.tracks.filter { c.clock.dateOf(it.createdAt) == date }.forEach {
                add(Triple(it.createdAt, 3, TodayLogged(it.title, "", valueRes = R.string.a_today_goal)))
            }
            logs.filter { it.rawImageUris.isNotEmpty() }.forEach { log ->
                add(Triple(log.occurredAt, 4, TodayLogged(log.rawText.orEmpty(), "", labelRes = R.string.a_today_photo)))
            }
        }.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }

        return TodayHomeState(
            loading = false,
            error = false,
            date = date,
            goalTitle = goal?.title,
            goalId = goal?.id,
            step = if (goal == null) null else step,
            doneToday = if (goal == null) null else doneToday,
            noGoal = goal == null,
            needsFirstStep = goal != null && units.isEmpty(),
            allDone = goal != null && units.isNotEmpty() && step == null,
            logged = logged,
        )
    }
}
