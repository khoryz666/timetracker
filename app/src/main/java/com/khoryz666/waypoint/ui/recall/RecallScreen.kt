package com.khoryz666.waypoint.ui.recall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.Grade
import com.khoryz666.waypoint.domain.Structured
import com.khoryz666.waypoint.ui.design.WpCard
import com.khoryz666.waypoint.ui.design.WpEmpty
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpField
import com.khoryz666.waypoint.ui.design.WpHeader
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

private sealed interface RecallLoad {
    data object Loading : RecallLoad
    data object Failed : RecallLoad
    data class Ready(
        val due: List<TrackUnit>,
        val recalls: List<LogEntry>,
        val units: List<TrackUnit>,
        val tracks: List<Track>,
    ) : RecallLoad
}

/** Recall quizzes opened from Route (rule 6). Works without AI using self-grading. */
@Composable
fun RecallScreen(c: AppContainer, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var tick by remember { mutableStateOf(System.currentTimeMillis()) }
    var retryKey by remember { mutableIntStateOf(0) }
    var actionError by remember { mutableStateOf<String?>(null) }
    val actionFailed = stringResource(R.string.r_action_error)
    val load by produceState<RecallLoad>(RecallLoad.Loading, c, tick, retryKey) {
        value = RecallLoad.Loading
        try {
            combine(
                c.db.units().observeDue(tick),
                c.db.logs().observeRecalls(),
                c.db.units().observeAll(),
                c.db.tracks().observeAll(),
            ) { due, recalls, units, tracks -> RecallLoad.Ready(due, recalls, units, tracks) }
                .collect { value = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            value = RecallLoad.Failed
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().systemBarsPadding(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { WpHeader(stringResource(R.string.r_recall_title), onBack = onBack) }
        actionError?.let { error ->
            item { WpError(error) }
        }
        when (val state = load) {
            RecallLoad.Loading -> item {
                Text(
                    stringResource(R.string.r_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RecallLoad.Failed -> item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    WpError(stringResource(R.string.r_error))
                    WpOutlineButton(stringResource(R.string.r_retry), onClick = { retryKey++ })
                }
            }
            is RecallLoad.Ready -> {
                val pending = state.recalls.filter { (it.structured as? Structured.Recall)?.pending == true }
                val pendingUnits = pending.mapNotNull { (it.structured as? Structured.Recall)?.unitId }.toSet()
                val dueOnly = state.due.filter { it.id !in pendingUnits }
                items(pending, key = { "recall-${it.id}" }) { log ->
                    RecallCard(
                        log = log,
                        c = c,
                        goalTitle = state.tracks.find { it.id == log.trackId }?.title.orEmpty(),
                        units = state.units,
                        onChanged = {
                            actionError = null
                            tick = System.currentTimeMillis()
                        },
                        onError = { actionError = actionFailed },
                    )
                }
                items(dueOnly, key = { "due-${it.id}" }) { unit ->
                    val title = state.tracks.find { it.id == unit.trackId }?.title.orEmpty()
                    WpCard {
                        Text(stringResource(R.string.r_recall_title), style = MaterialTheme.typography.titleMedium)
                        Text(unit.title, style = MaterialTheme.typography.bodyLarge)
                        if (title.isNotBlank()) Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        WpOutlineButton(stringResource(R.string.r_start_review), {
                            scope.launch {
                                actionError = null
                                runCatching { c.feedback.openRevision(unit) }
                                    .onFailure { actionError = actionFailed }
                                tick = System.currentTimeMillis()
                            }
                        })
                    }
                }
                if (pending.isEmpty() && dueOnly.isEmpty()) {
                    item { WpEmpty(stringResource(R.string.r_empty)) }
                }
            }
        }
    }
}

@Composable
private fun RecallCard(
    log: LogEntry,
    c: AppContainer,
    goalTitle: String,
    units: List<TrackUnit>,
    onChanged: () -> Unit,
    onError: () -> Unit,
) {
    val recall = log.structured as? Structured.Recall ?: return
    val scope = rememberCoroutineScope()
    var answer by remember(log.id) { mutableStateOf("") }
    var busy by remember(log.id) { mutableStateOf(false) }
    val stepTitle = units.find { it.id == recall.unitId }?.title
    WpCard {
        Text(stringResource(R.string.r_recall_title), style = MaterialTheme.typography.titleMedium)
        if (goalTitle.isNotBlank()) Text(goalTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!stepTitle.isNullOrBlank()) Text(stepTitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(recall.question, style = MaterialTheme.typography.bodyLarge)
        WpField(answer, { answer = it }, stringResource(R.string.r_answer_hint), singleLine = false)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Grade.SOLID to R.string.r_solid,
                Grade.PARTIAL to R.string.r_partial,
                Grade.WEAK to R.string.r_weak,
            ).forEach { (grade, label) ->
                WpOutlineButton(stringResource(label), {
                    if (!busy) {
                        busy = true
                        scope.launch {
                            val failed = runCatching { c.feedback.answerRecall(log, answer, grade) }.isFailure
                            busy = false
                            if (failed) onError() else onChanged()
                        }
                    }
                }, Modifier.weight(1f), enabled = !busy)
            }
        }
        WpOutlineButton(stringResource(R.string.r_skip), {
            if (!busy) {
                busy = true
                scope.launch {
                    val failed = runCatching { c.feedback.skipRecall(log) }.isFailure
                    busy = false
                    if (failed) onError() else onChanged()
                }
            }
        }, enabled = !busy)
    }
}
