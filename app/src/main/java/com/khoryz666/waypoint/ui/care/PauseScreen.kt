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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.CareRepository
import com.khoryz666.waypoint.domain.currentStep
import com.khoryz666.waypoint.ui.design.CloseIcon
import com.khoryz666.waypoint.ui.design.WpError
import com.khoryz666.waypoint.ui.design.WpOutlineButton
import com.khoryz666.waypoint.ui.design.WpPrimaryButton
import com.khoryz666.waypoint.ui.uiLang
import com.khoryz666.waypoint.work.CheckInNotifications
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalTime

private sealed interface PauseLoad {
    data object Loading : PauseLoad
    data object Failed : PauseLoad
    data class Ready(val settings: Settings, val tracks: List<Track>, val units: List<TrackUnit>) : PauseLoad
}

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
    var retryKey by remember { mutableIntStateOf(0) }
    val load by produceState<PauseLoad>(PauseLoad.Loading, c, retryKey) {
        value = PauseLoad.Loading
        try {
            combine(c.settings.settings, c.db.tracks().observeActive(), c.db.units().observeAll()) { s, tracks, units ->
                PauseLoad.Ready(s, tracks, units)
            }.collect { value = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            value = PauseLoad.Failed
        }
    }
    val ready = load as? PauseLoad.Ready
    val time = ready?.settings?.nudges?.checkInTime ?: LocalTime.of(21, 0)
    val step = remember(stepId, ready?.tracks, ready?.units) {
        val units = ready?.units.orEmpty()
        stepId?.let { id -> units.find { it.id == id } }
            ?: ready?.tracks?.firstOrNull()?.let { goal -> currentStep(units.filter { it.trackId == goal.id }) }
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
                if (ready != null) stringResource(R.string.k_pause_header, formatCheckInTime(time, lang)) else stringResource(R.string.k_loading),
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
                if (load is PauseLoad.Failed) {
                    WpError(stringResource(R.string.k_load_error))
                    WpOutlineButton(stringResource(R.string.k_retry), onClick = { retryKey++ })
                } else if (ready != null && step == null) {
                    Text(stringResource(R.string.k_pause_no_step), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                error?.let { WpError(it) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WpPrimaryButton(
                text = stringResource(R.string.k_pause_start),
                enabled = ready != null && step != null && !busy,
                onClick = { step?.let { s -> dismissAndRun { onStart(s.id) } } },
            )
            WpOutlineButton(
                text = stringResource(R.string.k_pause_tomorrow),
                enabled = ready != null && step != null && !busy,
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
