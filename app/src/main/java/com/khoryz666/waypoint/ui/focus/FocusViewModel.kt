package com.khoryz666.waypoint.ui.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.timer.TimerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FocusState(
    val loading: Boolean = true,
    val notFound: Boolean = false,
    val error: Boolean = false,
    val stepId: Long = 0,
    val title: String = "",
    val proof: String = "",
    val index: Int = 0,
    val total: Int = 0,
    val elapsedMs: Long = 0,
    val targetMinutes: Int = 25,
)

/** 06 Focus: one step, a running Session in Room, and the existing Tracker/TimerService controls. */
class FocusViewModel(private val c: AppContainer, private val stepId: Long) : ViewModel() {
    private data class Info(val stepId: Long, val title: String, val proof: String, val minutes: Int?, val index: Int, val total: Int)

    private val loading = MutableStateFlow(true)
    private val notFound = MutableStateFlow(false)
    private val error = MutableStateFlow(false)
    private val info = MutableStateFlow<Info?>(null)

    init {
        viewModelScope.launch {
            try {
                val unit = c.db.units().get(stepId)
                if (unit == null) {
                    notFound.value = true
                    return@launch
                }
                val all = c.db.units().forTrack(unit.trackId).sortedBy { it.order }
                info.value = Info(
                    stepId = unit.id,
                    title = unit.title,
                    proof = unit.proof,
                    minutes = unit.minutes,
                    index = all.indexOfFirst { it.id == unit.id } + 1,
                    total = all.size,
                )
                // Starting with no running session (or another track's) begins this step's session.
                c.tracker.switchTo(unit.trackId)
                TimerService.start(c.appContext)
            } catch (e: Exception) {
                error.value = true
            } finally {
                loading.value = false
            }
        }
    }

    private val header = combine(info, loading, notFound, error) { i, l, nf, e -> Quad(i, l, nf, e) }

    val state: StateFlow<FocusState> = combine(header, c.db.sessions().observeRunning(), c.clock.ticks(1_000)) { h, session, now ->
        FocusState(
            loading = h.b,
            notFound = h.c,
            error = h.d,
            stepId = h.a?.stepId ?: stepId,
            title = h.a?.title.orEmpty(),
            proof = h.a?.proof.orEmpty(),
            index = h.a?.index ?: 0,
            total = h.a?.total ?: 0,
            elapsedMs = session?.durationMs(now) ?: 0,
            targetMinutes = (h.a?.minutes ?: 25).coerceAtLeast(1),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FocusState())

    fun stopAndThen(action: () -> Unit) = viewModelScope.launch {
        runCatching { c.tracker.stop() }
        action()
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
