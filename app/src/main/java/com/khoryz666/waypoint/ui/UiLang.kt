package com.khoryz666.waypoint.ui

import androidx.compose.ui.platform.LocalConfiguration
import com.khoryz666.waypoint.domain.Lang

/** The app is English only; kept as a helper for formatting call sites. */
@androidx.compose.runtime.Composable
fun uiLang(): Lang = Lang.of(LocalConfiguration.current.locales[0].toLanguageTag())
