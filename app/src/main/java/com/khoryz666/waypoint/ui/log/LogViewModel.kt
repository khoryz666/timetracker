package com.khoryz666.waypoint.ui.log

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.domain.AppClock
import com.khoryz666.waypoint.domain.CareGate
import com.khoryz666.waypoint.domain.EntryDraft
import com.khoryz666.waypoint.domain.EntryRules
import com.khoryz666.waypoint.domain.EntryType
import com.khoryz666.waypoint.domain.LocalEntryParser
import com.khoryz666.waypoint.domain.ParseResult
import com.khoryz666.waypoint.domain.minorUnitFactor
import com.khoryz666.waypoint.domain.parseMinor
import com.khoryz666.waypoint.ingest.EntryAiOutcome
import com.khoryz666.waypoint.ingest.EntryAiParser
import com.khoryz666.waypoint.ingest.Inbox
import com.khoryz666.waypoint.ingest.LocalEntries
import com.khoryz666.waypoint.ingest.SavedLocalEntry
import com.khoryz666.waypoint.llm.AiClient
import com.khoryz666.waypoint.llm.AiError
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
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
    val aiLoading: Boolean = false,
    val aiError: AiError? = null,
)

class LogViewModel(
    private val ai: AiClient,
    private val settings: SettingsStore,
    private val clock: AppClock,
    private val entries: LocalEntries,
    activeTracks: Flow<List<Track>>,
    private val inboxFlow: MutableStateFlow<Inbox?>,
    private val importImage: (Uri) -> String?,
    private val deleteImages: (List<String>) -> Unit,
    private val cancelAsk: () -> Unit,
    onHardDay: () -> Unit = {},
) : ViewModel() {
    constructor(c: AppContainer, onHardDay: () -> Unit = {}) : this(
        ai = c.ai,
        settings = c.settings,
        clock = c.clock,
        entries = LocalEntries(c.db, c.clock),
        activeTracks = c.tracks.active,
        inboxFlow = c.inbox,
        importImage = { c.images.import(it) },
        deleteImages = { c.images.delete(it) },
        cancelAsk = { c.notifications.cancelAsk() },
        onHardDay = onHardDay,
    )

    private var hardDayListener: () -> Unit = onHardDay
    private val parser = LocalEntryParser(clock)
    private val aiParser = EntryAiParser(ai, clock) { settings.current() }

    private val input = MutableStateFlow("")
    private val images = MutableStateFlow(emptyList<Uri>())
    private val card = MutableStateFlow<LogConfirm?>(null)
    private val error = MutableStateFlow<LogError?>(null)
    private val saved = MutableStateFlow<SavedNotice?>(null)
    private val busy = MutableStateFlow(false)
    private val aiLoading = MutableStateFlow(false)
    private val aiError = MutableStateFlow<AiError?>(null)
    private var aiJob: Job? = null
    private var aiRequestId = 0
    private var pendingImagePaths: List<String> = emptyList()

    private data class Local(
        val input: String,
        val images: List<Uri>,
        val card: LogConfirm?,
        val error: LogError?,
        val saved: SavedNotice?,
    )

    private data class AiStatus(val loading: Boolean, val error: AiError?)

    private val local = combine(input, images, card, error, saved) { i, im, c, e, s -> Local(i, im, c, e, s) }
    private val settingsAndGoals = combine(settings.settings, activeTracks) { s, active -> s.profile.currency to active.map { it.title } }
    private val aiStatus = combine(aiLoading, aiError) { l, e -> AiStatus(l, e) }

    val state: StateFlow<LogUiState> = combine(local, settingsAndGoals, busy, aiStatus) { l, (currency, goals), b, a ->
        LogUiState(l.input, l.images, l.card, l.error, l.saved, b, currency, goals, clock.today(), a.loading, a.error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogUiState())

    init {
        viewModelScope.launch {
            inboxFlow.collect { inbox ->
                inbox ?: return@collect
                if (inbox.text.isNotEmpty()) input.value = inbox.text
                if (inbox.images.isNotEmpty()) images.value = (inbox.images + images.value).take(7)
                if (inbox.sessionId != null) cancelAsk()
                inboxFlow.value = null
            }
        }
    }

    /** Optional hook for the shared navigation graph to open 12 HardDay; no-op by default. */
    fun setHardDayListener(listener: () -> Unit) {
        hardDayListener = listener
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
        cancelAi()
        card.value = card.value?.let(change)
        error.value = null
        aiError.value = null
    }

    fun setCardType(type: EntryType) {
        val current = card.value ?: return
        cancelAi()
        card.value = current.copy(type = type)
        error.value = null
        aiError.value = null
    }

    fun setCardDate(date: LocalDate) {
        cancelAi()
        card.value = card.value?.copy(date = date)
        error.value = null
        aiError.value = null
    }

    fun submit() = viewModelScope.launch {
        val text = input.value.trim()
        if (text.isEmpty() && images.value.isEmpty()) return@launch
        clearPendingImages()
        cancelAi()
        error.value = null
        aiError.value = null
        busy.value = true
        try {
            val currentSettings = settings.current()
            if (CareGate.shouldOpenHardDay(text)) {
                card.value = null
                hardDayListener()
                return@launch
            }
            val imported = images.value.mapNotNull(importImage)
            pendingImagePaths = imported
            val currency = currentSettings.profile.currency
            val result = parser.parse(text)
            when (result) {
                is ParseResult.Confident -> {
                    if (result.entry.type == EntryType.SPENDING && currencyMismatch(text, currency)) {
                        // Do not silently relabel a foreign currency amount as the profile currency.
                        card.value = cardFrom(result.entry, text, currency)
                            .copy(type = EntryType.SPENDING)
                    } else try {
                        val handle = entries.save(result.entry, pendingImagePaths)
                        finishSaved(handle)
                    } catch (e: IllegalArgumentException) {
                        card.value = cardFrom(result.entry, text, currency)
                    }
                }
                is ParseResult.Uncertain -> {
                    card.value = cardFrom(result.entry, text, currency)
                    requestAi(result, text, currency, currentSettings)
                }
                is ParseResult.Unparsed -> {
                    card.value = LogConfirm(
                        type = if (imported.isNotEmpty()) EntryType.SLEEP else EntryType.GOAL,
                        date = clock.today(),
                        raw = text,
                    )
                    requestAi(result, text, currency, currentSettings)
                }
            }
            error.value = null
        } catch (e: Exception) {
            error.value = LogError.SAVE_FAILED
            clearPendingImages()
        } finally {
            busy.value = false
        }
    }

    private fun requestAi(local: ParseResult, raw: String, currency: String, current: Settings) {
        if (local is ParseResult.Confident || raw.isBlank()) return
        if (!EntryAiParser.available(current)) return
        aiJob?.cancel()
        val requestId = ++aiRequestId
        aiError.value = null
        aiLoading.value = true
        aiJob = viewModelScope.launch {
            try {
                val outcome = aiParser.parse(local) { hardDayListener() }
                if (requestId != aiRequestId) return@launch
                when (outcome) {
                    is EntryAiOutcome.Entry -> {
                        val shown = card.value
                        if (shown != null && shown.raw == raw) card.value = cardFrom(outcome.draft, raw, currency)
                    }
                    is EntryAiOutcome.Error -> aiError.value = outcome.error
                    is EntryAiOutcome.HardDay -> Unit
                    EntryAiOutcome.Skipped -> Unit
                }
            } finally {
                if (requestId == aiRequestId) aiLoading.value = false
            }
        }
    }

    private fun cancelAi() {
        aiRequestId++
        aiJob?.cancel()
        aiJob = null
        aiLoading.value = false
    }

    fun saveCard() = viewModelScope.launch {
        val current = card.value ?: return@launch
        val draft = buildDraft(current)
        if (draft == null) return@launch
        busy.value = true
        try {
            val handle = entries.save(draft, pendingImagePaths)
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
        cancelAi()
        card.value = null
        input.value = ""
        images.value = emptyList()
        error.value = null
        aiError.value = null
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
        val currency = settings.current().profile.currency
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
        date = entry.date ?: clock.today(),
        bed = entry.bed.orEmpty(),
        wake = entry.wake.orEmpty(),
        raw = raw,
    )

    private fun finishSaved(handle: SavedLocalEntry) {
        cancelAi()
        card.value = null
        input.value = ""
        images.value = emptyList()
        saved.value = SavedNotice(handle)
        error.value = null
        aiError.value = null
        if (handle.attachmentLogId != null) pendingImagePaths = emptyList() else clearPendingImages()
    }

    private fun clearPendingImages() {
        if (pendingImagePaths.isNotEmpty()) {
            deleteImages(pendingImagePaths)
            pendingImagePaths = emptyList()
        }
    }

    private fun amountText(minor: Long, currency: String): String {
        val factor = minorUnitFactor(currency)
        return BigDecimal(minor).divide(BigDecimal(factor)).stripTrailingZeros().toPlainString()
    }
    private fun currencyMismatch(text: String, profileCurrency: String): Boolean {
        val token = Regex("""(?i)(?:^|\s)(rm|myr|usd|sgd|eur|gbp)\b|(?<!\w)(\$|€|£)""").find(text) ?: return false
        val code = when (token.groupValues[1].uppercase()) {
            "RM", "MYR" -> "MYR"
            "USD" -> "USD"
            "SGD" -> "SGD"
            "EUR" -> "EUR"
            "GBP" -> "GBP"
            "" -> when (token.groupValues[2]) {
                "$" -> "USD"
                "€" -> "EUR"
                "£" -> "GBP"
                else -> ""
            }
            else -> ""
        }
        val profile = profileCurrency.uppercase()
        if (code.isEmpty()) return false
        if (code == profile) return false
        // Dollar sign is used by several currencies; accept it when the profile uses a dollar currency.
        if (token.groupValues[2] == "$" && profile in setOf("USD", "CAD", "AUD", "NZD", "SGD", "HKD")) return false
        return true
    }

}
