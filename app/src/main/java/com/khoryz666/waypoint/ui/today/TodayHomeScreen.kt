package com.khoryz666.waypoint.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.ui.design.CheckIcon
import com.khoryz666.waypoint.ui.design.PlusIcon
import com.khoryz666.waypoint.ui.design.SettingsIcon
import com.khoryz666.waypoint.ui.design.WpCard
import com.khoryz666.waypoint.ui.design.WpEmpty
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpHairline
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.theme.Ground
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.Muted
import com.khoryz666.waypoint.ui.theme.OnInk
import com.khoryz666.waypoint.ui.theme.Success
import com.khoryz666.waypoint.ui.theme.SurfaceWhite
import java.time.format.TextStyle

/** 04 Today: one next step, the log field and today's real entries (no streak). */
@Composable
fun TodayHomeScreen(
    vm: TodayHomeViewModel,
    onFocus: (Long) -> Unit,
    onLog: () -> Unit,
    onSettings: () -> Unit,
    onChooseGoal: () -> Unit = {},
    onAddFirstStep: (Long) -> Unit = {},
) {
    val state by vm.state.collectAsState()
    val locale = LocalConfiguration.current.locales[0]
    val dayName = state.date?.dayOfWeek?.getDisplayName(TextStyle.FULL, locale).orEmpty()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dayName, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
                state.goalTitle?.takeIf { !state.loading && !state.error }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
            }
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(SettingsIcon, contentDescription = stringResource(R.string.a_settings), tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(22.dp))
            }
        }

        when {
            state.loading -> Text(stringResource(R.string.a_loading), style = MaterialTheme.typography.bodyMedium, color = Muted)
            state.error -> WpError(stringResource(R.string.a_today_error))
            state.noGoal -> WpCard {
                Text(stringResource(R.string.a_today_choose_goal), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.a_today_no_goal_hint), style = MaterialTheme.typography.bodyMedium, color = Muted)
                WpPrimaryButton(stringResource(R.string.a_today_choose_goal), onClick = onChooseGoal)
            }
            state.needsFirstStep -> WpCard {
                Text(stringResource(R.string.a_today_add_first_step), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.a_today_no_steps_hint), style = MaterialTheme.typography.bodyMedium, color = Muted)
                state.goalId?.let { id -> WpPrimaryButton(stringResource(R.string.a_today_add_first_step), onClick = { onAddFirstStep(id) }) }
            }
            else -> {
                state.doneToday?.let { done ->
                    WpCard(padding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(CheckIcon, contentDescription = null, tint = Success, modifier = Modifier.size(22.dp))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.a_today_done), style = MaterialTheme.typography.labelMedium, color = Success)
                                Text(done.title, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
                state.step?.let { step ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Ink)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.a_today_step_of, step.index, step.total),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium,
                                color = OnInk,
                            )
                            step.minutes?.let {
                                Text(stringResource(R.string.a_today_minutes, it), style = MaterialTheme.typography.labelMedium, color = OnInk)
                            }
                        }
                        Text(
                            step.title,
                            style = MaterialTheme.typography.headlineMedium.copy(color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.SemiBold),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (step.proof.isNotBlank()) {
                                Text(step.proof, style = MaterialTheme.typography.bodyLarge, color = androidx.compose.ui.graphics.Color.White)
                            }
                            listOfNotNull(
                                step.after.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.j_after_value, it) },
                                step.place.takeIf { it.isNotEmpty() },
                            ).joinToString(", ").takeIf { it.isNotEmpty() }?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = OnInk)
                            }
                            if (step.isTomorrow) Text(stringResource(R.string.a_today_tomorrow), style = MaterialTheme.typography.bodyMedium, color = OnInk)
                        }
                        WpPrimaryButton(
                            stringResource(R.string.a_today_start),
                            onClick = { onFocus(step.stepId) },
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                if (state.allDone && state.doneToday == null) {
                    WpCard { WpEmpty(stringResource(R.string.a_today_all_done)) }
                } else if (state.allDone) {
                    Text(stringResource(R.string.a_today_all_done), style = MaterialTheme.typography.bodyMedium, color = Muted, modifier = Modifier.padding(horizontal = 4.dp))
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceWhite)
                .clickable(role = Role.Button, onClick = onLog)
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.a_today_what), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = Muted)
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Ground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(PlusIcon, contentDescription = null, tint = Ink, modifier = Modifier.size(22.dp))
            }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text(stringResource(R.string.a_today_logged), style = MaterialTheme.typography.labelMedium, color = Muted, modifier = Modifier.padding(bottom = 4.dp))
            if (state.logged.isEmpty()) {
                Text(stringResource(R.string.a_today_nothing_logged), style = MaterialTheme.typography.bodyMedium, color = Muted, modifier = Modifier.padding(vertical = 13.dp))
            } else {
                state.logged.forEachIndexed { index, entry ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            entry.labelRes?.let { stringResource(it) } ?: entry.label,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            entry.valueRes?.let { stringResource(it) } ?: entry.value,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Muted,
                        )
                    }
                    if (index != state.logged.lastIndex) WpHairline()
                }
            }
        }
    }
}
