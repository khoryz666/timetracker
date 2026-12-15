package com.khoryz666.waypoint.ui.care

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.stringResource
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.domain.Lang
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.time.LocalTime
import java.util.Locale

sealed interface SettingsLoadState {
    data object Loading : SettingsLoadState
    data class Ready(val settings: Settings) : SettingsLoadState
    data class Failed(val detail: String?) : SettingsLoadState
}

@Composable
fun rememberSettingsLoad(c: AppContainer, retryKey: Int): State<SettingsLoadState> =
    produceState<SettingsLoadState>(SettingsLoadState.Loading, c, retryKey) {
        value = SettingsLoadState.Loading
        c.settings.settings
            .map<Settings, SettingsLoadState> { SettingsLoadState.Ready(it) }
            .catch { emit(SettingsLoadState.Failed(it.message)) }
            .collect { value = it }
    }

/** "9:00 pm" in English; "21:00" in Chinese. */
@Composable
fun formatCheckInTime(time: LocalTime, lang: Lang): String {
    if (lang == Lang.ZH) return String.format(Locale.ROOT, "%02d:%02d", time.hour, time.minute)
    val h = if (time.hour % 12 == 0) 12 else time.hour % 12
    val suffix = stringResource(if (time.hour < 12) R.string.k_time_am else R.string.k_time_pm)
    return String.format(Locale.ROOT, "%d:%02d %s", h, time.minute, suffix)
}

/** "9 pm" or "9:30 pm" for the Nudges subtitle. */
@Composable
fun formatCheckInShort(time: LocalTime, lang: Lang): String {
    if (lang == Lang.ZH) return String.format(Locale.ROOT, "%02d:%02d", time.hour, time.minute)
    val h = if (time.hour % 12 == 0) 12 else time.hour % 12
    val suffix = stringResource(if (time.hour < 12) R.string.k_time_am else R.string.k_time_pm)
    return if (time.minute == 0) "$h $suffix" else String.format(Locale.ROOT, "%d:%02d %s", h, time.minute, suffix)
}
