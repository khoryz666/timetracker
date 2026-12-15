package com.khoryz666.waypoint.ui.life

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.SleepRecord
import com.khoryz666.waypoint.domain.formatMinutes
import com.khoryz666.waypoint.ingest.LocalEntries
import com.khoryz666.waypoint.ui.ConfirmDialog
import com.khoryz666.waypoint.ui.DateField
import com.khoryz666.waypoint.ui.TimeField
import com.khoryz666.waypoint.ui.design.WpCard
import com.khoryz666.waypoint.ui.design.WpEmpty
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpErrorRow
import com.khoryz666.waypoint.ui.design.WpHeader
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.log.formatSpacedMinutes
import com.khoryz666.waypoint.ui.theme.Muted
import com.khoryz666.waypoint.ui.uiLang
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private data class SleepDraft(
    val id: Long,
    val date: LocalDate,
    val bed: LocalTime,
    val wake: LocalTime,
    val isNew: Boolean,
)

/** Real nights from Room: list, add or edit a night by hand, delete. No chart. */
@Composable
fun SleepHistoryScreen(vm: SleepHistoryViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    val lang = uiLang()
    val locale = LocalConfiguration.current.locales[0]
    val today = remember { vm.today() }
    var editing by remember { mutableStateOf<SleepDraft?>(null) }
    var deleting by remember { mutableStateOf<SleepRecord?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WpHeader(title = stringResource(R.string.a_history_sleep_title), onBack = onBack)

        state.opError?.let { error ->
            WpErrorRow(stringResource(if (error == HistoryError.SAVE) R.string.a_history_save_error else R.string.a_history_delete_error))
        }

        when {
            state.loading -> Text(stringResource(R.string.a_loading), style = MaterialTheme.typography.bodyMedium, color = Muted)
            state.loadError -> WpError(stringResource(R.string.a_history_error))
            state.records.isEmpty() -> WpEmpty(
                title = stringResource(R.string.a_history_empty_sleep),
                action = {
                    WpPrimaryButton(stringResource(R.string.a_history_add_night), onClick = {
                        editing = SleepDraft(0, today, LocalTime.of(23, 30), LocalTime.of(7, 0), isNew = true)
                    })
                },
            )
            else -> {
                state.records.forEach { record ->
                    WpCard(
                        modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) {
                            editing = SleepDraft(
                                id = record.id,
                                date = record.date,
                                bed = record.bedAt?.let(vm::timeOf) ?: LocalTime.of(23, 30),
                                wake = record.wakeAt?.let(vm::timeOf) ?: LocalTime.of(7, 0),
                                isNew = false,
                            )
                        },
                        padding = 16.dp,
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(record.date),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                formatSpacedMinutes(record.totalMin.toLong(), lang),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                WpPrimaryButton(stringResource(R.string.a_history_add_night), onClick = {
                    editing = SleepDraft(0, today, LocalTime.of(23, 30), LocalTime.of(7, 0), isNew = true)
                })
            }
        }
    }

    editing?.let { draft ->
        SleepEditDialog(
            draft = draft,
            onDismiss = { editing = null },
            onSave = { date, bed, wake ->
                if (vm.save(draft.id, date, bed, wake)) {
                    editing = null
                    true
                } else false
            },
            onDelete = if (draft.isNew) null else {
                { editing = null; deleting = state.records.find { it.id == draft.id } }
            },
        )
    }

    deleting?.let { record ->
        ConfirmDialog(
            title = stringResource(R.string.a_history_delete_night),
            text = stringResource(R.string.a_history_delete_night_text),
            confirm = stringResource(R.string.a_delete),
            onDismiss = { deleting = null },
            onConfirm = {
                vm.delete(record.id)
                deleting = null
            },
        )
    }
}

@Composable
private fun SleepEditDialog(
    draft: SleepDraft,
    onDismiss: () -> Unit,
    onSave: (LocalDate, LocalTime, LocalTime) -> Boolean,
    onDelete: (() -> Unit)?,
) {
    var date by remember(draft) { mutableStateOf(draft.date) }
    var bed by remember(draft) { mutableStateOf(draft.bed) }
    var wake by remember(draft) { mutableStateOf(draft.wake) }
    var invalid by remember(draft) { mutableStateOf(false) }
    val lang = uiLang()
    val total = LocalEntries.sleepMinutes("%02d:%02d".format(bed.hour, bed.minute), "%02d:%02d".format(wake.hour, wake.minute))
    val valid = total != null && total in com.khoryz666.waypoint.domain.EntryRules.SLEEP_MINUTES
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (draft.isNew) R.string.a_history_add_night else R.string.a_history_edit_night)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateField(stringResource(R.string.a_history_wake_date), date) { date = it; invalid = false }
                TimeField(stringResource(R.string.a_history_bed_time), bed, fallback = LocalTime.of(23, 30)) { bed = it; invalid = false }
                TimeField(stringResource(R.string.a_history_wake_time), wake, fallback = LocalTime.of(7, 0)) { wake = it; invalid = false }
                if (total != null && valid) {
                    Text(formatMinutes(total.toLong(), lang), style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
                if (invalid || !valid) {
                    Text(stringResource(R.string.a_history_invalid_sleep), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.a_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (onSave(date, bed, wake)) Unit else invalid = true }) {
                Text(stringResource(R.string.a_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.a_cancel)) } },
    )
}
