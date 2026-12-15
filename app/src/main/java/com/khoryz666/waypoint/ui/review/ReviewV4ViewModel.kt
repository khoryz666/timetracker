package com.khoryz666.waypoint.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.ReviewDraft
import com.khoryz666.waypoint.domain.ReviewPeriod
import com.khoryz666.waypoint.domain.ReviewSource
import com.khoryz666.waypoint.domain.ReviewStats
import com.khoryz666.waypoint.domain.WaypointJson
import com.khoryz666.waypoint.llm.AiError
import com.khoryz666.waypoint.ui.coach.WeekSummaryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ReviewV4UiState(
    val loading: Boolean = true,
    val loadError: Boolean = false,
    val saveError: Boolean = false,
    val loaded: ReviewV4Loaded? = null,
    val draft: ReviewDraft = ReviewDraft(),
    val editing: Boolean = false,
    val busy: Boolean = false,
    val lang: Lang = Lang.EN,
    val writtenAt: LocalDate? = null,
)

class ReviewV4ViewModel(private val c: AppContainer) : ViewModel() {
    private val weeks = WeekSummaryRepository(c.db, c.settings, c.clock)
    private val store = ReviewV4Store(c.db, c.clock)
    private val service = ReviewV4Service(
        db = c.db,
        settings = c.settings,
        ai = c.ai,
        clock = c.clock,
        weeks = weeks,
        store = store,
        statsJson = { start ->
            WaypointJson.encodeToString(ReviewStats.serializer(), c.reviews.stats(ReviewPeriod.WEEK, start))
        },
    )
    private val _state = MutableStateFlow(ReviewV4UiState())
    val state: StateFlow<ReviewV4UiState> = _state.asStateFlow()
    private var baseDraft: ReviewDraft? = null

    init {
        load()
    }

    fun retry() {
        if (_state.value.loading) return
        _state.update { it.copy(loading = true, loadError = false) }
        load()
    }

    private fun load() {
        viewModelScope.launch {
            try {
                val s = c.settings.current()
                val loaded = service.load()
                baseDraft = loaded.draft
                val writtenAt = loaded.existing?.submittedAt?.let { c.clock.dateOf(it) } ?: c.clock.today()
                _state.value = ReviewV4UiState(
                    loading = false,
                    loaded = loaded,
                    draft = loaded.draft,
                    lang = s.profile.language,
                    writtenAt = writtenAt,
                )
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, loadError = true) }
            }
        }
    }

    fun toggleEdit() {
        val s = _state.value
        if (s.editing) {
            baseDraft?.let { d -> _state.update { it.copy(draft = d, editing = false, saveError = false) } }
        } else {
            baseDraft = s.draft
            _state.update { it.copy(editing = true, saveError = false) }
        }
    }

    fun setWhatWorked(text: String) = _state.update { it.copy(draft = it.draft.copy(whatWorked = text), saveError = false) }
    fun setWhatGotInWay(text: String) = _state.update { it.copy(draft = it.draft.copy(whatGotInWay = text), saveError = false) }
    fun setChange(text: String) = _state.update { it.copy(draft = it.draft.copy(change = text), saveError = false) }

    fun useThis(onSaved: () -> Unit = {}) {
        val s = _state.value
        val loaded = s.loaded ?: return
        if (s.busy) return
        _state.update { it.copy(busy = true, saveError = false) }
        viewModelScope.launch {
            try {
                val saved = service.save(loaded, s.draft, loaded.writtenBy, s.lang)
                baseDraft = s.draft
                _state.update {
                    it.copy(
                        busy = false,
                        editing = false,
                        loaded = loaded.copy(existing = saved, saved = true),
                        writtenAt = saved.submittedAt?.let { at -> c.clock.dateOf(at) },
                    )
                }
                onSaved()
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, saveError = true) }
            }
        }
    }
}
