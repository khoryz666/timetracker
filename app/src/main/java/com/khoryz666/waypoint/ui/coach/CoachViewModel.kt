package com.khoryz666.waypoint.ui.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.data.CoachMessage
import com.khoryz666.waypoint.domain.CoachQuestion
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.formatWeekRange
import com.khoryz666.waypoint.domain.weekStart
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.ui.goals.GoalRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek

data class CoachUiState(
    val loading: Boolean = true,
    val loadError: Boolean = false,
    val messages: List<CoachMessage> = emptyList(),
    val aiOn: Boolean = false,
    val input: String = "",
    val sending: Boolean = false,
    val error: AiError? = null,
    val lang: Lang = Lang.EN,
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
)

class CoachViewModel(private val c: AppContainer) : ViewModel() {
    private val weeks = WeekSummaryRepository(c.db, c.settings, c.clock)
    private val service = CoachService(c.db, c.settings, c.ai, c.clock, weeks, GoalRepository(c.db, c.clock, c.settings))

    private val _state = MutableStateFlow(CoachUiState())
    val state: StateFlow<CoachUiState> = _state.asStateFlow()

    private val _hardDayTick = MutableStateFlow(0)
    val hardDayTick: StateFlow<Int> = _hardDayTick.asStateFlow()

    init {
        viewModelScope.launch {
            c.db.coach().observeAll().collect { messages ->
                _state.update { it.copy(messages = messages) }
            }
        }
        viewModelScope.launch {
            c.settings.settings.collect { s ->
                _state.update {
                    it.copy(aiOn = s.aiEnabled && s.hasApiKey, lang = s.profile.language, weekStart = s.profile.weekStart)
                }
            }
        }
        loadInitialFinding()
    }

    fun retry() {
        if (_state.value.loading) return
        _state.update { it.copy(loading = true, loadError = false) }
        loadInitialFinding()
    }

    private fun loadInitialFinding() {
        viewModelScope.launch {
            try {
                service.ensureInitialFinding()
                _state.update { it.copy(loading = false, loadError = false) }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, loadError = true) }
            }
        }
    }

    fun setInput(text: String) {
        _state.update { it.copy(input = text, error = null) }
    }

    fun send() {
        val text = _state.value.input.trim()
        if (text.isEmpty() || _state.value.sending) return
        _state.update { it.copy(input = "", sending = true, error = null) }
        viewModelScope.launch {
            try {
                val turn = service.sendText(text)
                _state.update { it.copy(sending = false, error = turn.error) }
                if (turn.hardDay) _hardDayTick.value += 1
            } catch (e: Exception) {
                _state.update { it.copy(sending = false, error = AiError.BAD_RESPONSE) }
            }
        }
    }

    fun ask(question: CoachQuestion, displayText: String) {
        if (_state.value.sending) return
        _state.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            try {
                service.askQuestion(question, displayText)
            } catch (e: Exception) {
                _state.update { it.copy(error = AiError.BAD_RESPONSE) }
            } finally {
                _state.update { it.copy(sending = false) }
            }
        }
    }

    fun acceptSuggestion(message: CoachMessage) {
        val lang = _state.value.lang
        viewModelScope.launch { service.acceptSuggestion(message, lang) }
    }

    fun disagree(message: CoachMessage) {
        val lang = _state.value.lang
        viewModelScope.launch { service.disagree(message, lang) }
    }

    /** Date range for the "Your log, ..." row behind a stored judgement. */
    fun logRange(createdAt: Long): String {
        val s = _state.value
        val date = c.clock.dateOf(createdAt)
        val start = date.weekStart(s.weekStart)
        return formatWeekRange(start, start.plusDays(6), s.lang)
    }
}
