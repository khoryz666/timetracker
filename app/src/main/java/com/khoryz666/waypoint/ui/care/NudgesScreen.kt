package com.khoryz666.waypoint.ui.care

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.Nudges
import com.khoryz666.waypoint.ui.TimeDialog
import com.khoryz666.waypoint.ui.design.BackIcon
import com.khoryz666.waypoint.ui.design.ChevronRightIcon
import com.khoryz666.waypoint.ui.design.WpCard
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpHairline
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.theme.Ink
import com.khoryz666.waypoint.ui.theme.Line
import com.khoryz666.waypoint.ui.theme.SurfaceWhite
import com.khoryz666.waypoint.ui.uiLang
import com.khoryz666.waypoint.work.CheckInScheduler
import kotlinx.coroutines.launch

/** 14 Nudges: every method the app uses to influence the user; each switch really turns it off. */
@Composable
fun NudgesScreen(c: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lang = uiLang()
    var retryKey by remember { mutableIntStateOf(0) }
    val load by rememberSettingsLoad(c, retryKey)
    var actionError by remember { mutableStateOf<String?>(null) }
    var timePicker by remember { mutableStateOf(false) }
    val saveFailed = stringResource(R.string.k_save_failed)

    fun update(change: (Nudges) -> Nudges, reschedule: Boolean = false) {
        scope.launch {
            actionError = null
            runCatching { c.settings.update { it.copy(nudges = change(it.nudges)) } }
                .onSuccess {
                    if (reschedule) runCatching { CheckInScheduler.scheduleAll(context.applicationContext, c) }
                }
                .onFailure { actionError = saveFailed }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(BackIcon, contentDescription = stringResource(R.string.k_back), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
            }
            Text(
                stringResource(R.string.k_settings),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
            )
        }
        Text(
            stringResource(R.string.k_nudges_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        when (val state = load) {
            SettingsLoadState.Loading -> Text(
                stringResource(R.string.k_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is SettingsLoadState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WpError(stringResource(R.string.k_load_error))
                WpOutlineButton(stringResource(R.string.k_retry), onClick = { retryKey++ })
            }
            is SettingsLoadState.Ready -> {
                val s = state.settings
                val nudges = s.nudges
                Column(Modifier.fillMaxWidth()) {
                    NudgeSwitchRow(
                        title = stringResource(R.string.k_nudges_small_steps),
                        subtitle = stringResource(R.string.k_nudges_small_steps_sub),
                        checked = nudges.smallSteps,
                        onChange = { on -> update({ it.copy(smallSteps = on) }) },
                    )
                    WpHairline()
                    NudgeSwitchRow(
                        title = stringResource(R.string.k_nudges_time_place),
                        subtitle = stringResource(R.string.k_nudges_time_place_sub),
                        checked = nudges.setTimePlace,
                        onChange = { on -> update({ it.copy(setTimePlace = on) }) },
                    )
                    WpHairline()
                    NudgeSwitchRow(
                        title = stringResource(R.string.k_nudges_evening),
                        subtitle = stringResource(
                            R.string.k_nudges_evening_sub,
                            formatCheckInShort(nudges.checkInTime, lang),
                        ),
                        checked = nudges.eveningCheckIn,
                        onChange = { on -> update({ it.copy(eveningCheckIn = on) }, reschedule = true) },
                    )
                    WpHairline()
                    NudgeSwitchRow(
                        title = stringResource(R.string.k_nudges_proof),
                        subtitle = stringResource(R.string.k_nudges_proof_sub),
                        checked = nudges.proofOfWork,
                        onChange = { on -> update({ it.copy(proofOfWork = on) }) },
                    )
                    WpHairline()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button) { timePicker = true }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            stringResource(R.string.k_nudges_check_in_time),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            formatCheckInTime(nudges.checkInTime, lang),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(ChevronRightIcon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
                actionError?.let { WpError(it) }
                WpCard {
                    Text(
                        stringResource(R.string.k_nudges_never_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        stringResource(R.string.k_nudges_never_body),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (timePicker) {
                    TimeDialog(
                        initial = nudges.checkInTime,
                        onDismiss = { timePicker = false },
                        onPick = { picked ->
                            timePicker = false
                            update({ it.copy(checkInTime = picked) }, reschedule = true)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NudgeSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            Modifier
                .width(56.dp)
                .heightIn(min = 48.dp)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .width(56.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (checked) Ink else Line)
                    .padding(4.dp),
                contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(SurfaceWhite))
            }
        }
    }
}
