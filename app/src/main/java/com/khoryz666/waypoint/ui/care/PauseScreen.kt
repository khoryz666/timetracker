package com.khoryz666.waypoint.ui.care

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.domain.CareRepository
import com.khoryz666.waypoint.domain.currentStep
import com.khoryz666.waypoint.ui.design.CloseIcon
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.uiLang
import com.khoryz666.waypoint.work.CheckInNotifications
import kotlinx.coroutines.launch
import java.time.LocalTime

/** 11 Pause: the evening check-in screen opened from the notification or Routes.PAUSE. */
@Composable
fun PauseScreen(
    c: AppContainer,
    stepId: Long? = null,
    onClose: () -> Unit,
    onStart: (Long) -> Unit,
    onNudges: () -> Unit,
    onTomorrow: ((Long) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lang = uiLang()
    val load by rememberSettingsLoad(c, 0)
    val settings = (load as? SettingsLoadState.Ready)?.settings ?: Settings()
    val time = settings.nudges.checkInTime.takeIf { load is SettingsLoadState.Ready } ?: LocalTime.of(21, 0)
    val tracks by c.db.tracks().observeActive().collectAsState(initial = emptyList())
    val units by c.db.units().observeAll().collectAsState(initial = emptyList())
    val step = remember(stepId, tracks, units) {
        stepId?.let { id -> units.find { it.id == id } }
            ?: tracks.firstOrNull()?.let { goal -> currentStep(units.filter { it.trackId == goal.id }) }
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val repo = remember(c) { CareRepository(c.db, c.settings, c.clock) }
    val moveFailed = stringResource(R.string.k_hard_day_rest_failed)

    fun dismissAndRun(block: () -> Unit) {
        CheckInNotifications.cancel(context)
        block()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(R.string.k_pause_header, formatCheckInTime(time, lang)),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(CloseIcon, contentDescription = stringResource(R.string.k_close), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(top = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(stringResource(R.string.k_pause_title), style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    stringResource(R.string.k_pause_subtitle),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (step == null) {
                    Text(stringResource(R.string.k_pause_no_step), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                error?.let { WpError(it) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WpPrimaryButton(
                text = stringResource(R.string.k_pause_start),
                enabled = step != null && !busy,
                onClick = { step?.let { s -> dismissAndRun { onStart(s.id) } } },
            )
            WpOutlineButton(
                text = stringResource(R.string.k_pause_tomorrow),
                enabled = step != null && !busy,
                onClick = {
                    val id = step?.id
                    if (id != null) {
                        scope.launch {
                            busy = true
                            error = null
                            runCatching { repo.moveStepToTomorrow(id) }
                                .onSuccess { moved ->
                                    busy = false
                                    if (moved) {
                                        dismissAndRun { (onTomorrow ?: { onClose() })(id) }
                                    } else {
                                        error = moveFailed
                                    }
                                }
                                .onFailure {
                                    busy = false
                                    error = moveFailed
                                }
                        }
                    }
                },
            )
            WpOutlineButton(
                text = stringResource(R.string.k_pause_not_tonight),
                enabled = !busy,
                onClick = { dismissAndRun(onClose) },
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onNudges),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.k_pause_set_link),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
