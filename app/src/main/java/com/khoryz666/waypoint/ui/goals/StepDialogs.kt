package com.khoryz666.waypoint.ui.goals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.StepPlan
import com.khoryz666.waypoint.domain.StepSplit
import com.khoryz666.waypoint.domain.defaultSplit
import com.khoryz666.waypoint.domain.formatGoalDate
import com.khoryz666.waypoint.ui.DateDialog
import com.khoryz666.waypoint.ui.design.WpHairline
import com.khoryz666.waypoint.ui.design.WpField
import java.time.LocalDate

/** Editable text of one step. */
data class StepFields(
    val title: String = "",
    val proof: String = "",
    val after: String = "",
    val place: String = "",
    val minutes: String = "",
)

fun StepPlan.toFields() = StepFields(title, proof, after, place, minutes?.toString().orEmpty())
fun StepFields.toPlan() = StepPlan(title.trim(), proof.trim(), after.trim(), place.trim(), minutes.toIntOrNull()?.takeIf { it > 0 })
fun TrackUnit.toFields() = StepFields(title, proof, after, place, minutes?.toString().orEmpty())
fun StepFields.applyTo(unit: TrackUnit, scheduledFor: LocalDate?) = unit.copy(
    title = title.trim(),
    proof = proof.trim(),
    after = after.trim(),
    place = place.trim(),
    minutes = minutes.toIntOrNull()?.takeIf { it > 0 },
    scheduledFor = scheduledFor,
)

@Composable
fun StepFieldsDialog(
    title: String,
    initial: StepFields,
    lang: Lang,
    scheduledFor: LocalDate? = null,
    showSchedule: Boolean = false,
    today: LocalDate = LocalDate.now(),
    canDelete: Boolean = false,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (StepFields, LocalDate?) -> Unit,
    extraActions: (@Composable () -> Unit)? = null,
) {
    var fields by remember(initial) { mutableStateOf(initial) }
    var date by remember(initial, scheduledFor) { mutableStateOf(scheduledFor) }
    var pickDate by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WpField(fields.title, { fields = fields.copy(title = it) }, stringResource(R.string.j_title), label = stringResource(R.string.j_title))
                WpField(fields.proof, { fields = fields.copy(proof = it) }, stringResource(R.string.j_proof_done_when), label = stringResource(R.string.j_proof_done_when))
                WpField(fields.after, { fields = fields.copy(after = it) }, stringResource(R.string.j_after_hint), label = stringResource(R.string.j_after))
                WpField(fields.place, { fields = fields.copy(place = it) }, stringResource(R.string.j_where_hint), label = stringResource(R.string.j_where))
                WpField(
                    fields.minutes,
                    { input -> if (input.all(Char::isDigit)) fields = fields.copy(minutes = input) },
                    stringResource(R.string.j_minutes_placeholder),
                    label = stringResource(R.string.j_minutes_label),
                    keyboardType = KeyboardType.Number,
                    minHeight = 48.dp,
                )
                if (showSchedule) {
                    WpHairline()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { pickDate = true },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.j_scheduled_for), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(date?.let { formatGoalDate(it, lang) } ?: stringResource(R.string.j_set_date), style = MaterialTheme.typography.titleSmall)
                    }
                    if (date != null) {
                        Text(
                            stringResource(R.string.j_remove_date),
                            Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { date = null }.padding(vertical = 14.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                extraActions?.invoke()
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(fields, date) }, enabled = fields.title.isNotBlank()) {
                Text(stringResource(R.string.j_save))
            }
        },
        dismissButton = {
            Row {
                if (canDelete && onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.j_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.j_cancel)) }
            }
        },
    )
    if (pickDate) {
        DateDialog(date ?: today, onDismiss = { pickDate = false }) {
            date = it
            pickDate = false
        }
    }
}

@Composable
fun SplitStepDialog(
    step: TrackUnit,
    lang: Lang,
    onDismiss: () -> Unit,
    onConfirm: (StepSplit) -> Unit,
) {
    val defaults = remember(step, lang) { defaultSplit(step, lang) }
    var firstTitle by remember(defaults) { mutableStateOf(defaults.firstTitle) }
    var firstProof by remember(defaults) { mutableStateOf(defaults.firstProof) }
    var firstMinutes by remember(defaults) { mutableStateOf(defaults.firstMinutes?.toString().orEmpty()) }
    var secondTitle by remember(defaults) { mutableStateOf(defaults.secondTitle) }
    var secondProof by remember(defaults) { mutableStateOf(defaults.secondProof) }
    var secondMinutes by remember(defaults) { mutableStateOf(defaults.secondMinutes?.toString().orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.j_split_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.j_split_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.j_split_first), style = MaterialTheme.typography.titleSmall)
                WpField(firstTitle, { firstTitle = it }, stringResource(R.string.j_title), label = stringResource(R.string.j_title))
                WpField(firstProof, { firstProof = it }, stringResource(R.string.j_proof_done_when), label = stringResource(R.string.j_proof_done_when))
                WpField(
                    firstMinutes,
                    { input -> if (input.all(Char::isDigit)) firstMinutes = input },
                    stringResource(R.string.j_minutes_placeholder),
                    label = stringResource(R.string.j_minutes_label),
                    keyboardType = KeyboardType.Number,
                    minHeight = 48.dp,
                )
                WpHairline(Modifier.padding(vertical = 4.dp))
                Text(stringResource(R.string.j_split_second), style = MaterialTheme.typography.titleSmall)
                WpField(secondTitle, { secondTitle = it }, stringResource(R.string.j_title), label = stringResource(R.string.j_title))
                WpField(secondProof, { secondProof = it }, stringResource(R.string.j_proof_done_when), label = stringResource(R.string.j_proof_done_when))
                WpField(
                    secondMinutes,
                    { input -> if (input.all(Char::isDigit)) secondMinutes = input },
                    stringResource(R.string.j_minutes_placeholder),
                    label = stringResource(R.string.j_minutes_label),
                    keyboardType = KeyboardType.Number,
                    minHeight = 48.dp,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        StepSplit(
                            firstTitle = firstTitle.trim(),
                            firstProof = firstProof.trim(),
                            firstAfter = defaults.firstAfter,
                            firstPlace = defaults.firstPlace,
                            firstMinutes = firstMinutes.toIntOrNull()?.takeIf { it > 0 },
                            secondTitle = secondTitle.trim(),
                            secondProof = secondProof.trim(),
                            secondAfter = defaults.secondAfter,
                            secondPlace = defaults.secondPlace,
                            secondMinutes = secondMinutes.toIntOrNull()?.takeIf { it > 0 },
                        ),
                    )
                },
                enabled = firstTitle.isNotBlank() && secondTitle.isNotBlank(),
            ) {
                Text(stringResource(R.string.j_split_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.j_cancel)) } },
    )
}
