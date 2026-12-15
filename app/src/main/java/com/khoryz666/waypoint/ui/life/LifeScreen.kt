package com.khoryz666.waypoint.ui.life

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.domain.formatMoney
import com.khoryz666.waypoint.domain.parseHm
import com.khoryz666.waypoint.ui.design.WpEmpty
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpHairline
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.log.formatSpacedMinutes
import com.khoryz666.waypoint.ui.theme.Muted
import com.khoryz666.waypoint.ui.uiLang
import java.time.format.TextStyle

/** 13 Life: sleep and spending cards (open their histories), pattern line, Add entry. No charts. */
@Composable
fun LifeScreen(
    vm: LifeViewModel,
    onLog: () -> Unit,
    onSleepHistory: () -> Unit,
    onSpendingHistory: () -> Unit,
) {
    val state by vm.state.collectAsState()
    val lang = uiLang()
    var edit by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            stringResource(R.string.a_life_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.heightIn(min = 48.dp),
        )

        when {
            state.loading -> Text(stringResource(R.string.a_loading), style = MaterialTheme.typography.bodyMedium, color = Muted)
            state.error -> WpError(stringResource(R.string.a_life_error))
            else -> {
                val dash = stringResource(R.string.a_life_dash)
                val sleepRows = listOf(
                    stringResource(R.string.a_life_last_night) to (state.lastNightMin?.let { formatSpacedMinutes(it.toLong(), lang) } ?: dash),
                    stringResource(R.string.a_life_weekly_average) to (state.weeklyAvgMin?.let { formatSpacedMinutes(it.toLong(), lang) } ?: dash),
                    stringResource(R.string.a_life_target) to targetText(state.targetMin, state.targetMaxMin, lang),
                )
                LifeCard(stringResource(R.string.a_life_sleep), sleepRows, onSleepHistory)

                val monthName = state.month?.month?.getDisplayName(TextStyle.FULL, locale).orEmpty()
                val monthText = state.month?.let { m ->
                    val spent = formatMoney(state.monthSpendMinor, state.currency)
                    val budget = state.monthBudgetMinor
                    if (budget != null) stringResource(R.string.a_life_of, spent, formatMoney(budget, state.currency)) else spent
                }.orEmpty()
                val savingsGoal = state.savingsGoalMinor
                val spendingRows = buildList {
                    add(stringResource(R.string.a_life_today) to formatMoney(state.todaySpendMinor, state.currency))
                    add(monthName to monthText)
                    if (savingsGoal != null) {
                        add(
                            (state.savingsName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.a_life_savings)) to
                                stringResource(
                                    R.string.a_life_of,
                                    formatMoney(state.savingsBalanceMinor, state.currency),
                                    formatMoney(savingsGoal, state.currency),
                                ),
                        )
                    }
                }
                LifeCard(stringResource(R.string.a_life_spending), spendingRows, onSpendingHistory)

                Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!state.hasSleep && !state.hasSpending) {
                        WpEmpty(
                            title = stringResource(R.string.a_life_empty),
                            hint = stringResource(R.string.a_life_empty_hint),
                        )
                    } else if (state.patternNights >= 2) {
                        Text(
                            stringResource(R.string.a_life_pattern_short),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            if (state.patternNights == 2) stringResource(R.string.a_life_pattern_two) else stringResource(R.string.a_life_pattern_n, state.patternNights),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Muted,
                        )
                    } else {
                        Text(stringResource(R.string.a_life_pattern_thin), style = MaterialTheme.typography.bodyMedium, color = Muted)
                    }
                }
            }
        }

        WpOutlineButton(stringResource(R.string.a_life_add_entry), onClick = onLog)
        WpOutlineButton(stringResource(R.string.extra_edit_targets), onClick = { edit = true })
    }
    if (edit) {
        EditTargetsDialog(state, lang, onDismiss = { edit = false }) { sMin, sMax, budget, name, savings ->
            vm.updateTargets(sMin, sMax, budget, name, savings)
            edit = false
        }
    }
}

@Composable
private fun EditTargetsDialog(
    state: LifeState,
    lang: com.khoryz666.waypoint.domain.Lang,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Long?, String?, Long?) -> Unit,
) {
    var sleepMin by remember { mutableStateOf("%d:%02d".format(state.targetMin / 60, state.targetMin % 60)) }
    var sleepMax by remember { mutableStateOf("%d:%02d".format(state.targetMaxMin / 60, state.targetMaxMin % 60)) }
    var budget by remember { mutableStateOf(state.monthBudgetMinor?.let { (it / 100.0).toString() } ?: "") }
    var savingsName by remember { mutableStateOf(state.savingsName.orEmpty()) }
    var savingsAmount by remember { mutableStateOf(state.savingsGoalMinor?.let { (it / 100.0).toString() } ?: "") }
    var bad by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.extra_edit_targets)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(sleepMin, { sleepMin = it }, label = { Text(stringResource(R.string.extra_sleep_min)) }, singleLine = true)
                OutlinedTextField(sleepMax, { sleepMax = it }, label = { Text(stringResource(R.string.extra_sleep_max)) }, singleLine = true)
                OutlinedTextField(budget, { budget = it }, label = { Text(stringResource(R.string.extra_month_budget)) }, singleLine = true)
                OutlinedTextField(savingsName, { savingsName = it }, label = { Text(stringResource(R.string.extra_savings_name)) }, singleLine = true)
                OutlinedTextField(savingsAmount, { savingsAmount = it }, label = { Text(stringResource(R.string.extra_savings_amount)) }, singleLine = true)
                if (bad) Text(stringResource(R.string.extra_bad_number), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val mn = parseHm(sleepMin)
                val mx = parseHm(sleepMax)
                val b = budget.trim().let { if (it.isEmpty()) null else it.toDoubleOrNull()?.let { d -> (d * 100).toLong().takeIf { v -> v > 0 } } }
                val sv = savingsAmount.trim().let { if (it.isEmpty()) null else it.toDoubleOrNull()?.let { d -> (d * 100).toLong().takeIf { v -> v > 0 } } }
                if (mn == null || mx == null || (budget.isNotBlank() && b == null) || (savingsAmount.isNotBlank() && sv == null)) {
                    bad = true
                } else {
                    onSave(mn, mx, b, savingsName, sv)
                }
            }) { Text(stringResource(R.string.extra_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.extra_cancel)) } },
    )
}

@Composable
private fun targetText(min: Int, max: Int, lang: com.khoryz666.waypoint.domain.Lang): String =
    if (min == max) formatSpacedMinutes(min.toLong(), lang)
    else "${formatSpacedMinutes(min.toLong(), lang)} – ${formatSpacedMinutes(max.toLong(), lang)}"

@Composable
private fun LifeCard(title: String, rows: List<Pair<String, String>>, onClick: () -> Unit) {
    val rowStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        rows.forEachIndexed { index, (label, value) ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(label, Modifier.weight(1f), style = rowStyle, color = Muted)
                Text(value, style = rowStyle.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
            }
            if (index != rows.lastIndex) WpHairline()
        }
    }
}
