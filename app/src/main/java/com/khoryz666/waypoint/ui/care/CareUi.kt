package com.khoryz666.waypoint.ui.care

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.domain.Lang
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.time.LocalTime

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
fun formatCheckInTime(time: LocalTime, lang: Lang): String {
    if (lang == Lang.ZH) return "%02d:%02d".format(time.hour, time.minute)
    val h = if (time.hour % 12 == 0) 12 else time.hour % 12
    val suffix = if (time.hour < 12) "am" else "pm"
    return "%d:%02d %s".format(h, time.minute, suffix)
}

/** "9 pm" or "9:30 pm" for the Nudges subtitle. */
fun formatCheckInShort(time: LocalTime, lang: Lang): String {
    if (lang == Lang.ZH) return "%02d:%02d".format(time.hour, time.minute)
    val h = if (time.hour % 12 == 0) 12 else time.hour % 12
    val suffix = if (time.hour < 12) "am" else "pm"
    return if (time.minute == 0) "$h $suffix" else "%d:%02d %s".format(h, time.minute, suffix)
}
