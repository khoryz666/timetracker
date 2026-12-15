package com.khoryz666.waypoint.ui.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.currentStep
import com.khoryz666.waypoint.domain.formatGoalDate
import com.khoryz666.waypoint.domain.isStepDone
import com.khoryz666.waypoint.domain.stepTimingLabel
import com.khoryz666.waypoint.ui.ConfirmDialog
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.design.CheckIcon
import com.khoryz666.waypoint.ui.design.WpEmpty
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.theme.Accent
import com.khoryz666.waypoint.ui.theme.ControlOutline
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.Line
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

private sealed interface RouteTrackLoad {
    data object Loading : RouteTrackLoad
    data object Failed : RouteTrackLoad
    data class Ready(val track: Track?) : RouteTrackLoad
}

private sealed interface RouteUnitsLoad {
    data object Loading : RouteUnitsLoad
    data object Failed : RouteUnitsLoad
    data class Ready(val units: List<TrackUnit>) : RouteUnitsLoad
}

/**
 * 08 Route: all steps of the active goal in order, editable and splittable. Recall opens
 * through [onRecall]; proof/focus open from the current step's edit sheet.
 */
@Composable
fun RouteScreen(
    c: AppContainer,
    goalId: Long? = null,
    onToday: () -> Unit = {},
    onOpenFocus: (Long) -> Unit = {},
    onOpenProof: (Long) -> Unit = {},
    onRecall: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    onAddGoal: (() -> Unit)? = null,
) {
    val vm: GoalViewModel = viewModel { GoalViewModel(c) }
    val settings by vm.settings.collectAsState()
    val vmError by vm.error.collectAsState()
    val genericError = stringResource(R.string.a_error_generic)
    val locale = LocalConfiguration.current.locales[0]
    val lang = Lang.of(locale.toLanguageTag())
    var retryKey by remember { mutableStateOf(0) }
    val trackLoad by remember(c, goalId, retryKey) {
        val flow = if (goalId != null) c.tracks.observe(goalId) else c.tracks.active.map { it.firstOrNull() }
        flow.map<Track?, RouteTrackLoad> { RouteTrackLoad.Ready(it) }.catch { emit(RouteTrackLoad.Failed) }
    }.collectAsState(initial = RouteTrackLoad.Loading)
    val track = (trackLoad as? RouteTrackLoad.Ready)?.track
    val unitsLoad by remember(c, track?.id, retryKey) {
        track?.id?.let { id ->
            c.db.units().observeFor(id).map<List<TrackUnit>, RouteUnitsLoad> { RouteUnitsLoad.Ready(it) }
                .catch { emit(RouteUnitsLoad.Failed) }
        } ?: flowOf(RouteUnitsLoad.Ready(emptyList()))
    }.collectAsState(initial = RouteUnitsLoad.Loading)
    val units = (unitsLoad as? RouteUnitsLoad.Ready)?.units.orEmpty()
    val due by remember(c) { c.db.units().observeDue(c.clock.now()) }.collectAsState(initial = emptyList())
    val today = c.clock.today()
    val current = currentStep(units)
    var editingId by remember { mutableStateOf<Long?>(null) }
    var adding by remember { mutableStateOf(false) }
    var splittingId by remember { mutableStateOf<Long?>(null) }
    var deleteId by remember { mutableStateOf<Long?>(null) }
    val editing = units.find { it.id == editingId }
    val splitting = units.find { it.id == splittingId }
    val deleting = units.find { it.id == deleteId }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp)
            .padding(top = 12.dp, bottom = 12.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            when (val load = trackLoad) {
                RouteTrackLoad.Loading -> Text(
                    stringResource(R.string.a_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RouteTrackLoad.Failed -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    WpError(stringResource(R.string.a_error_generic))
                    WpOutlineButton(stringResource(R.string.j_retry), onClick = { retryKey++ })
                }
                is RouteTrackLoad.Ready -> {
                    val t = load.track
                    if (t == null) {
                        WpEmpty(
                            title = stringResource(R.string.j_no_goal),
                            hint = stringResource(R.string.j_no_goal_hint),
                            action = onAddGoal?.let { action ->
                                { WpPrimaryButton(stringResource(R.string.j_choose_goal), action) }
                            },
                        )
                    } else {
                        RouteHeader(t, onBack)
                        val done = units.count { isStepDone(it) }
                        Row(
                            Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.j_steps_done_of, done, units.size),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            t.targetDate?.let { date ->
                                Text(
                                    stringResource(R.string.j_finish_by_date, formatGoalDate(date, lang)),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button, onClick = onRecall)
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.j_recall), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                stringResource(R.string.j_recall_due, due.size),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        when (unitsLoad) {
                            RouteUnitsLoad.Loading -> Text(
                                stringResource(R.string.a_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            RouteUnitsLoad.Failed -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                WpError(stringResource(R.string.a_error_generic))
                                WpOutlineButton(stringResource(R.string.j_retry), onClick = { retryKey++ })
                            }
                            is RouteUnitsLoad.Ready -> {
                                if (units.isEmpty()) {
                                    WpEmpty(
                                        title = stringResource(R.string.j_start_small),
                                        hint = stringResource(R.string.j_no_steps_hint),
                                        action = {
                                            WpOutlineButton(stringResource(R.string.j_add_first_step), onClick = { adding = true })
                                        },
                                    )
                                } else {
                                    val ordered = units.sortedBy { it.order }
                                    // One step a day: once a step is done today, the next one waits for tomorrow, as on Today.
                                    val doneToday = units.any { u -> isStepDone(u) && u.doneAt?.let { c.clock.dateOf(it) } == today }
                                    Column(Modifier.padding(top = 8.dp)) {
                                        ordered.forEachIndexed { index, unit ->
                                            RouteStepRow(
                                                unit = unit,
                                                isCurrent = unit.id == current?.id,
                                                isLast = index == ordered.lastIndex,
                                                timing = if (unit.id == current?.id && doneToday) {
                                                    lang.t("Tomorrow")
                                                } else {
                                                    stepTimingLabel(
                                                        unit = unit,
                                                        isCurrent = unit.id == current?.id,
                                                        today = today,
                                                        doneDate = unit.doneAt?.let { c.clock.dateOf(it) },
                                                        lang = lang,
                                                    )
                                                },
                                                onClick = { editingId = unit.id },
                                            )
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
                                }
                            }
                        }
                    }
                }
            }
        }
        vmError?.let { WpError(it.ifBlank { genericError }) }
        if (track != null && units.isNotEmpty()) {
            if (current == null) {
                Text(
                    stringResource(R.string.j_all_done),
                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                WpOutlineButton(stringResource(R.string.j_back_to_today), onClick = onToday)
            } else if (settings.nudges.smallSteps) {
                WpOutlineButton(
                    text = stringResource(R.string.j_make_today_smaller),
                    onClick = { splittingId = current.id },
                )
            }
        }
    }

    editing?.let { unit ->
        val isCurrent = unit.id == current?.id
        StepFieldsDialog(
            title = stringResource(R.string.j_edit_step),
            initial = unit.toFields(),
            lang = lang,
            scheduledFor = unit.scheduledFor,
            showSchedule = true,
            today = today,
            canDelete = true,
            onDelete = {
                editingId = null
                deleteId = unit.id
            },
            onDismiss = { editingId = null },
            onSave = { fields, date ->
                vm.saveStep(fields.applyTo(unit, date)) { editingId = null }
            },
            extraActions = if (isCurrent) {
                {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            editingId = null
                            onOpenFocus(unit.id)
                        }) { Text(stringResource(R.string.j_start_focus)) }
                        TextButton(onClick = {
                            editingId = null
                            onOpenProof(unit.id)
                        }) { Text(stringResource(R.string.j_finish_step)) }
                    }
                }
            } else {
                null
            },
        )
    }
    if (adding && track != null) {
        val base = TrackUnit(trackId = track!!.id, order = units.size, title = "", scheduledFor = today)
        StepFieldsDialog(
            title = stringResource(R.string.j_new_step),
            initial = units.lastOrNull()?.toFields()?.copy(title = "", proof = "") ?: StepFields(minutes = "25"),
            lang = lang,
            scheduledFor = today,
            showSchedule = true,
            today = today,
            onDismiss = { adding = false },
            onSave = { fields, date ->
                vm.saveStep(fields.applyTo(base, date)) { adding = false }
            },
        )
    }
    splitting?.let { unit ->
        SplitStepDialog(
            step = unit,
            lang = lang,
            onDismiss = { splittingId = null },
            onConfirm = { parts ->
                vm.splitStep(unit, parts) { splittingId = null }
            },
        )
    }
    deleting?.let { unit ->
        ConfirmDialog(
            title = stringResource(R.string.j_delete_step),
            text = stringResource(R.string.j_delete_step_body),
            confirm = stringResource(R.string.j_delete),
            onDismiss = { deleteId = null },
        ) {
            vm.deleteStep(unit)
            deleteId = null
        }
    }
}

@Composable
private fun RouteHeader(track: Track, onBack: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(BackIcon, contentDescription = stringResource(R.string.j_back), tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        Text(
            track.title,
            Modifier.weight(1f),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun RouteStepRow(
    unit: TrackUnit,
    isCurrent: Boolean,
    isLast: Boolean,
    timing: String,
    onClick: () -> Unit,
) {
    val done = isStepDone(unit)
    val lineColor = if (done) Ink else Line
    Box(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .drawBehind {
                if (!isLast) {
                    val x = 13.dp.toPx()
                    drawLine(
                        color = lineColor,
                        start = Offset(x, 26.dp.toPx()),
                        end = Offset(x, size.height),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
            },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 42.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                unit.title,
                style = if (isCurrent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (isCurrent || done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(timing, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StepCircle(done = done, isCurrent = isCurrent)
    }
}

@Composable
private fun StepCircle(done: Boolean, isCurrent: Boolean) {
    val modifier = Modifier.size(26.dp)
    when {
        done -> Box(
            modifier.clip(CircleShape).background(Ink),
            contentAlignment = Alignment.Center,
        ) {
            Icon(CheckIcon, contentDescription = stringResource(R.string.j_done), tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(15.dp))
        }
        isCurrent -> Box(
            modifier.clip(CircleShape).background(Ink),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(16.dp).clip(CircleShape).background(Accent))
        }
        else -> Box(
            modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background)
                .border(2.dp, ControlOutline, CircleShape),
        )
    }
}
