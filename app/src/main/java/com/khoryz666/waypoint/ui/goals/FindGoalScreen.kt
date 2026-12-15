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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.domain.GoalTemplates
import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.formatGoalDate
import com.khoryz666.waypoint.ui.DateDialog
import com.khoryz666.waypoint.ui.design.WpHairline
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.design.WpField
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.theme.AccentTint
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.Line
import com.khoryz666.waypoint.ui.theme.Muted
import com.khoryz666.waypoint.ui.theme.SurfaceWhite
import java.time.LocalDate

/** 02 FindGoal: turn a vague wish into a goal with a finish line and date, without AI. */
@Composable
fun FindGoalScreen(
    onBack: () -> Unit,
    onSteps: (goalTitle: String, finishLine: String, targetDate: LocalDate?) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val lang = Lang.of(locale.toLanguageTag())
    var idea by remember { mutableStateOf("") }
    var selectedIndex by remember { mutableStateOf(0) }
    var own by remember { mutableStateOf(false) }
    var customFinish by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf<LocalDate?>(LocalDate.now().plusDays(30)) }
    var pickDate by remember { mutableStateOf(false) }
    val options = remember(idea, lang) { GoalTemplates.finishLines(idea, lang) }
    LaunchedEffect(options) { if (!own) selectedIndex = 0 }
    val finishLine = if (own) customFinish.trim() else options.getOrElse(selectedIndex.coerceIn(0, options.lastIndex)) { "" }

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
                stringResource(R.string.j_step_1_of_2),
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
            Text(
                stringResource(R.string.j_find_goal_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            WpField(
                value = idea,
                onValueChange = { idea = it },
                placeholder = stringResource(R.string.j_idea_hint),
                label = stringResource(R.string.j_your_idea),
                minHeight = 56.dp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.j_give_finish_line),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                options.forEachIndexed { index, option ->
                    FinishOptionRow(
                        text = option,
                        selected = !own && index == selectedIndex.coerceIn(0, options.lastIndex),
                        onClick = {
                            own = false
                            selectedIndex = index
                            customFinish = option
                        },
                    )
                }
                FinishOptionRow(
                    text = stringResource(R.string.j_write_my_own),
                    selected = own,
                    onClick = {
                        if (customFinish.isBlank()) customFinish = options.getOrElse(selectedIndex.coerceIn(0, options.lastIndex)) { "" }
                        own = true
                    },
                )
                if (own) {
                    WpField(
                        value = customFinish,
                        onValueChange = { customFinish = it },
                        placeholder = stringResource(R.string.j_finish_line_hint),
                        label = stringResource(R.string.j_finish_line),
                        minHeight = 56.dp,
                    )
                }
            }
            Column {
                WpHairline()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) { pickDate = true }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.j_finish_by),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            targetDate?.let { formatGoalDate(it, lang) } ?: stringResource(R.string.j_set_date),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (targetDate == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (targetDate != null) {
                        Box(
                            Modifier
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) { targetDate = null }
                                .padding(start = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(R.string.j_clear_date),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        WpPrimaryButton(
            text = stringResource(R.string.j_make_steps),
            onClick = { onSteps(finishLine, finishLine, targetDate) },
            enabled = finishLine.isNotBlank(),
        )
    }
    if (pickDate) {
        DateDialog(targetDate ?: LocalDate.now().plusDays(30), onDismiss = { pickDate = false }) {
            targetDate = it
            pickDate = false
        }
    }
}

@Composable
private fun FinishOptionRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) AccentTint else SurfaceWhite)
            .border(if (selected) 2.dp else 1.dp, if (selected) Ink else Line, RoundedCornerShape(14.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp), color = Ink, fontWeight = FontWeight.Medium)
    }
}
