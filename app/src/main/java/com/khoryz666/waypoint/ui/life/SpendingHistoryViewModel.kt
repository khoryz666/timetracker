package com.khoryz666.waypoint.ui.life

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.data.BalanceEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class SpendingHistoryState(
    val loading: Boolean = true,
    val loadError: Boolean = false,
    val records: List<BalanceEvent> = emptyList(),
    val currency: String = "USD",
    val opError: HistoryError? = null,
)

class SpendingHistoryViewModel(private val c: AppContainer) : ViewModel() {
    private val opError = MutableStateFlow<HistoryError?>(null)

    val state: StateFlow<SpendingHistoryState> = combine(c.db.balance().observeAll(), c.settings.settings, opError) { events, settings, error ->
        SpendingHistoryState(
            loading = false,
            records = events.sortedWith(compareByDescending<BalanceEvent> { it.occurredAt }.thenByDescending { it.id }),
            currency = settings.profile.currency,
            opError = error,
        )
    }.catch { emit(SpendingHistoryState(loading = false, loadError = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SpendingHistoryState())

    fun dateOf(epochMs: Long): LocalDate = c.clock.dateOf(epochMs)

    fun delete(id: Long) = viewModelScope.launch {
        try {
            c.db.balance().softDelete(id, c.clock.now())
            opError.value = null
        } catch (e: Exception) {
            opError.value = HistoryError.DELETE
        }
    }
}
