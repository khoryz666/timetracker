package com.khoryz666.waypoint.ui.log

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.domain.EntryDraft
import com.khoryz666.waypoint.domain.EntryRules
import com.khoryz666.waypoint.domain.EntryType
import com.khoryz666.waypoint.domain.LocalEntryParser
import com.khoryz666.waypoint.domain.ParseResult
import com.khoryz666.waypoint.domain.minorUnitFactor
import com.khoryz666.waypoint.domain.parseMinor
import com.khoryz666.waypoint.ingest.LocalEntries
import com.khoryz666.waypoint.ingest.SavedLocalEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate

enum class LogError { TITLE, TITLE_LONG, GOAL, MINUTES, AMOUNT, SLEEP, BED_WAKE, DATE, SAVE_FAILED }

/** The editable confirm card (rule 2, wireframe 05). All values are the text the user sees. */
data class LogConfirm(
    val type: EntryType,
    val title: String = "",
    val note: String = "",
    val minutes: String = "",
    val amount: String = "",
    val date: LocalDate,
    val bed: String = "",
    val wake: String = "",
    val raw: String = "",
)

data class SavedNotice(val handle: SavedLocalEntry)

data class LogUiState(
    val input: String = "",
    val images: List<Uri> = emptyList(),
    val card: LogConfirm? = null,
    val error: LogError? = null,
    val saved: SavedNotice? = null,
    val busy: Boolean = false,
    val currency: String = "USD",
    val goals: List<String> = emptyList(),
    val today: LocalDate = LocalDate.now(),
)

class LogViewModel(private val c: AppContainer) : ViewModel() {
    private val parser = LocalEntryParser(c.clock)
    private val entries = LocalEntries(c.db, c.clock)

    private val input = MutableStateFlow("")
    private val images = MutableStateFlow(emptyList<Uri>())
    private val card = MutableStateFlow<LogConfirm?>(null)
    private val error = MutableStateFlow<LogError?>(null)
    private val saved = MutableStateFlow<SavedNotice?>(null)
    private val busy = MutableStateFlow(false)
    private var pendingImagePaths: List<String> = emptyList()

    private data class Local(
        val input: String,
        val images: List<Uri>,
        val card: LogConfirm?,
        val error: LogError?,
        val saved: SavedNotice?,
    )

    private val local = combine(input, images, card, error, saved) { i, im, c, e, s -> Local(i, im, c, e, s) }
    private val settingsAndGoals = combine(c.settings.settings, c.tracks.active) { s, active -> s.profile.currency to active.map { it.title } }

    val state: StateFlow<LogUiState> = combine(local, settingsAndGoals, busy) { l, (currency, goals), b ->
        LogUiState(l.input, l.images, l.card, l.error, l.saved, b, currency, goals, c.clock.today())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogUiState())

    init {
        viewModelScope.launch {
            c.inbox.collect { inbox ->
                inbox ?: return@collect
                if (inbox.text.isNotEmpty()) input.value = inbox.text
                if (inbox.images.isNotEmpty()) images.value = (inbox.images + images.value).take(7)
                if (inbox.sessionId != null) c.notifications.cancelAsk()
                c.inbox.value = null
            }
        }
    }

    fun setInput(text: String) {
        input.value = text
        error.value = null
    }

    fun addImages(uris: List<Uri>) {
        images.value = (images.value + uris).take(7)
        error.value = null
    }

    fun removeImages() {
        images.value = emptyList()
    }

    fun updateCard(change: (LogConfirm) -> LogConfirm) {
        card.value = card.value?.let(change)
        error.value = null
    }

    fun setCardType(type: EntryType) {
        val current = card.value ?: return
        card.value = current.copy(type = type)
        error.value = null
    }

    fun setCardDate(date: LocalDate) {
        card.value = card.value?.copy(date = date)
        error.value = null
    }

    fun submit() = viewModelScope.launch {
        val text = input.value.trim()
        if (text.isEmpty() && images.value.isEmpty()) return@launch
        clearPendingImages()
        busy.value = true
        try {
            val imported = images.value.mapNotNull { c.images.import(it) }
            pendingImagePaths = imported
            val currency = c.settings.current().profile.currency
            val result = parser.parse(text)
            when (result) {
                is ParseResult.Confident -> {
                    try {
                        val handle = entries.save(result.entry)
                        finishSaved(handle)
                    } catch (e: IllegalArgumentException) {
                        card.value = cardFrom(result.entry, text, currency)
                    }
                }
                is ParseResult.Uncertain -> card.value = cardFrom(result.entry, text, currency)
                is ParseResult.Unparsed -> card.value = LogConfirm(
                    type = if (imported.isNotEmpty()) EntryType.SLEEP else EntryType.GOAL,
                    date = c.clock.today(),
                    raw = text,
                )
            }
            error.value = null
        } catch (e: Exception) {
            error.value = LogError.SAVE_FAILED
            clearPendingImages()
        } finally {
            busy.value = false
        }
    }

    fun saveCard() = viewModelScope.launch {
        val current = card.value ?: return@launch
        val draft = buildDraft(current)
        if (draft == null) return@launch
        busy.value = true
        try {
            val handle = entries.save(draft)
            finishSaved(handle)
        } catch (e: IllegalArgumentException) {
            error.value = LogError.SAVE_FAILED
        } catch (e: Exception) {
            error.value = LogError.SAVE_FAILED
        } finally {
            busy.value = false
        }
    }

    fun discardCard() {
        card.value = null
        input.value = ""
        images.value = emptyList()
        error.value = null
        clearPendingImages()
    }

    fun undo() = viewModelScope.launch {
        val notice = saved.value ?: return@launch
        busy.value = true
        try {
            entries.undo(notice.handle)
            saved.value = null
            error.value = null
        } catch (e: Exception) {
            error.value = LogError.SAVE_FAILED
        } finally {
            busy.value = false
        }
    }

    private suspend fun buildDraft(card: LogConfirm): EntryDraft? {
        val currency = c.settings.current().profile.currency
        val date = card.date
        val draft = when (card.type) {
            EntryType.GOAL -> {
                val title = card.title.trim()
                if (title.isEmpty()) return fail(LogError.TITLE)
                if (title.length > EntryRules.GOAL_TITLE_LENGTH.last) return fail(LogError.TITLE_LONG)
                EntryDraft(EntryType.GOAL, title = title, raw = card.raw)
            }
            EntryType.FOCUS -> {
                val minutes = card.minutes.trim().toIntOrNull()
                if (minutes == null || minutes !in EntryRules.FOCUS_MINUTES) return fail(LogError.MINUTES)
                val title = card.title.trim()
                if (title.isEmpty()) return fail(LogError.GOAL)
                if (title.length > 120) return fail(LogError.TITLE_LONG)
                EntryDraft(EntryType.FOCUS, title = title, minutes = minutes, date = date, raw = card.raw)
            }
            EntryType.SPENDING -> {
                val amount = parseMinor(card.amount.trim(), currency)
                if (amount == null || amount !in EntryRules.SPENDING_MINOR) return fail(LogError.AMOUNT)
                EntryDraft(EntryType.SPENDING, note = card.note.trim().ifEmpty { null }, amountMinor = amount, date = date, raw = card.raw)
            }
            EntryType.SLEEP -> {
                val bed = card.bed.trim().ifEmpty { null }
                val wake = card.wake.trim().ifEmpty { null }
                val typedTotal = card.minutes.trim().toIntOrNull()
                val total = when {
                    bed != null && wake != null -> LocalEntries.sleepMinutes(bed, wake) ?: return fail(LogError.BED_WAKE)
                    bed != null || wake != null -> return fail(LogError.BED_WAKE)
                    else -> typedTotal ?: return fail(LogError.SLEEP)
                }
                if (total !in EntryRules.SLEEP_MINUTES) return fail(LogError.SLEEP)
                EntryDraft(EntryType.SLEEP, minutes = total, date = date, bed = bed, wake = wake, raw = card.raw)
            }
        }
        error.value = null
        return draft
    }

    private fun fail(kind: LogError): EntryDraft? {
        error.value = kind
        return null
    }

    private fun cardFrom(entry: EntryDraft, raw: String, currency: String): LogConfirm = LogConfirm(
        type = entry.type,
        title = entry.title.orEmpty(),
        note = entry.note.orEmpty(),
        minutes = entry.minutes?.toString().orEmpty(),
        amount = entry.amountMinor?.let { amountText(it, currency) }.orEmpty(),
        date = entry.date ?: c.clock.today(),
        bed = entry.bed.orEmpty(),
        wake = entry.wake.orEmpty(),
        raw = raw,
    )

    private fun finishSaved(handle: SavedLocalEntry) {
        card.value = null
        input.value = ""
        images.value = emptyList()
        saved.value = SavedNotice(handle)
        error.value = null
        clearPendingImages()
    }

    private fun clearPendingImages() {
        if (pendingImagePaths.isNotEmpty()) {
            c.images.delete(pendingImagePaths)
            pendingImagePaths = emptyList()
        }
    }

    private fun amountText(minor: Long, currency: String): String {
        val factor = minorUnitFactor(currency)
        return BigDecimal(minor).divide(BigDecimal(factor)).stripTrailingZeros().toPlainString()
    }
}
