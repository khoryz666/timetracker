package com.khoryz666.waypoint.ui.life

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.data.SleepRecord
import com.khoryz666.waypoint.domain.EntryRules
import com.khoryz666.waypoint.domain.SleepSource
import com.khoryz666.waypoint.ingest.LocalEntries
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

enum class HistoryError { SAVE, DELETE }

data class SleepHistoryState(
    val loading: Boolean = true,
    val loadError: Boolean = false,
    val records: List<SleepRecord> = emptyList(),
    val opError: HistoryError? = null,
)

class SleepHistoryViewModel(private val c: AppContainer) : ViewModel() {
    private val opError = MutableStateFlow<HistoryError?>(null)

    val state: StateFlow<SleepHistoryState> = combine(
        c.db.sleep().observeBetween(LocalDate.of(1900, 1, 1), LocalDate.of(2200, 1, 1)),
        opError,
    ) { records, error ->
        SleepHistoryState(
            loading = false,
            records = records.sortedWith(compareByDescending<SleepRecord> { it.date }.thenByDescending { it.id }),
            opError = error,
        )
    }.catch { emit(SleepHistoryState(loading = false, loadError = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SleepHistoryState())

    fun timeOf(epochMs: Long): LocalTime = c.clock.timeOf(epochMs)
    fun today(): LocalDate = c.clock.today()

    /** Saves a night by hand. Returns false when the times are not a valid night (1-16 hours). */
    fun save(id: Long, date: LocalDate, bed: LocalTime, wake: LocalTime): Boolean {
        val bedText = "%02d:%02d".format(bed.hour, bed.minute)
        val wakeText = "%02d:%02d".format(wake.hour, wake.minute)
        val total = LocalEntries.sleepMinutes(bedText, wakeText)
        if (total == null || total !in EntryRules.SLEEP_MINUTES) return false
        viewModelScope.launch {
            try {
                val record = LocalEntries.buildSleepRecord(date, bedText, wakeText, total, c.clock, id).copy(source = SleepSource.MANUAL)
                c.db.sleep().put(record)
                opError.value = null
            } catch (e: Exception) {
                opError.value = HistoryError.SAVE
            }
        }
        return true
    }

    fun delete(id: Long) = viewModelScope.launch {
        try {
            c.db.sleep().delete(id)
            opError.value = null
        } catch (e: Exception) {
            opError.value = HistoryError.DELETE
        }
    }

    fun clearOpError() {
        opError.value = null
    }
}
