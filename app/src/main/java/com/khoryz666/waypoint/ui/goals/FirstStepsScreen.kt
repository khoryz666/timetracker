package com.khoryz666.waypoint.ui.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.domain.GoalTemplates
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.StepPlan
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.design.WpCard
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpHairline
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.theme.Accent
import java.time.LocalDate

/** 03 FirstSteps: editable small steps, cue/place/minutes, then creates the active goal. */
@Composable
fun FirstStepsScreen(
    c: AppContainer,
    goalTitle: String,
    finishLine: String,
    targetDate: LocalDate?,
    onBack: () -> Unit,
    onCreated: (Long) -> Unit,
) {
    val vm: GoalViewModel = viewModel { GoalViewModel(c) }
    val busy by vm.busy.collectAsState()
    val vmError by vm.error.collectAsState()
    val genericError = stringResource(R.string.a_error_generic)
    val locale = LocalConfiguration.current.locales[0]
    val lang = Lang.of(locale.toLanguageTag())
    val initial = remember(goalTitle, finishLine, lang) { GoalTemplates.steps("$goalTitle $finishLine", lang) }
    var steps by remember(initial) { mutableStateOf(initial) }
    var selectedIndex by remember { mutableStateOf(0) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }
    var validation by remember { mutableStateOf<Int?>(null) }
    val selected = steps.getOrNull(selectedIndex) ?: steps.firstOrNull()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp)
            .padding(top = 12.dp, bottom = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(BackIcon, contentDescription = stringResource(R.string.j_back), tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                stringResource(R.string.j_step_2_of_2),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
            )
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.j_start_small), style = MaterialTheme.typography.headlineLarge)
                Text(
                    stringResource(R.string.j_steps_summary, steps.size),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (steps.isEmpty()) {
                WpCard {
                    Text(
                        stringResource(R.string.j_no_steps),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                WpCard(padding = 6.dp) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                        steps.forEachIndexed { index, plan ->
                            PlanStepRow(
                                index = index,
                                plan = plan,
                                selected = index == (selected?.let { steps.indexOf(it) } ?: 0),
                                onClick = {
                                    selectedIndex = index
                                    editingIndex = index
                                },
                            )
                            if (index < steps.lastIndex) WpHairline()
                        }
                    }
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { adding = true },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.j_add_step), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
            selected?.let { plan ->
                Column {
                    Text(
                        stringResource(R.string.j_when),
                        Modifier.padding(bottom = 6.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    WhenRow(stringResource(R.string.j_after), plan.after.ifBlank { "—" }) {
                        selectedIndex = steps.indexOf(plan).coerceAtLeast(0)
                        editingIndex = steps.indexOf(plan).takeIf { it >= 0 }
                    }
                    WpHairline()
                    WhenRow(stringResource(R.string.j_where), plan.place.ifBlank { "—" }) {
                        selectedIndex = steps.indexOf(plan).coerceAtLeast(0)
                        editingIndex = steps.indexOf(plan).takeIf { it >= 0 }
                    }
                    WpHairline()
                    WhenRow(
                        stringResource(R.string.j_for),
                        plan.minutes?.let { stringResource(R.string.j_minutes_n, it) } ?: "—",
                    ) {
                        selectedIndex = steps.indexOf(plan).coerceAtLeast(0)
                        editingIndex = steps.indexOf(plan).takeIf { it >= 0 }
                    }
                }
            }
        }
        (validation?.let { stringResource(it) } ?: vmError?.ifBlank { genericError })?.let { WpError(it) }
        if (busy) {
            Text(
                stringResource(R.string.a_loading),
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            stringResource(R.string.j_written_on_phone_edit),
            Modifier.fillMaxWidth().padding(bottom = 10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        WpPrimaryButton(
            text = stringResource(R.string.j_start),
            enabled = !busy,
            onClick = {
                validation = when {
                    steps.isEmpty() -> R.string.j_no_steps
                    steps.any { it.title.isBlank() } -> R.string.j_step_title_required
                    else -> null
                }
                if (validation == null) vm.createGoal(goalTitle, finishLine, targetDate, steps, onCreated)
            },
        )
    }

    editingIndex?.let { index ->
        val plan = steps.getOrNull(index) ?: return@let
        StepFieldsDialog(
            title = stringResource(R.string.j_edit_step),
            initial = plan.toFields(),
            lang = lang,
            canDelete = true,
            onDelete = {
                steps = steps.filterIndexed { i, _ -> i != index }
                selectedIndex = selectedIndex.coerceIn(0, (steps.size - 1).coerceAtLeast(0))
                editingIndex = null
            },
            onDismiss = { editingIndex = null },
            onSave = { fields, _ ->
                steps = steps.mapIndexed { i, old -> if (i == index) fields.toPlan() else old }
                editingIndex = null
            },
        )
    }
    if (adding) {
        val seed = steps.lastOrNull()?.toFields()?.copy(title = "", proof = "") ?: StepFields(minutes = "25")
        StepFieldsDialog(
            title = stringResource(R.string.j_new_step),
            initial = seed,
            lang = lang,
            onDismiss = { adding = false },
            onSave = { fields, _ ->
                steps = steps + fields.toPlan()
                selectedIndex = steps.lastIndex
                adding = false
            },
        )
    }
}

@Composable
private fun PlanStepRow(index: Int, plan: StepPlan, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (selected) Accent else MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Text((index + 1).toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(plan.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            if (plan.proof.isNotBlank()) {
                Text(
                    stringResource(R.string.j_proof_line_row, plan.proof),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WhenRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
