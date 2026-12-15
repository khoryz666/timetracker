package com.khoryz666.waypoint.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.khoryz666.waypoint.R

// Approved design tokens (rule 5). Wireframes win on look; these names are used across screens.
val Ground = Color(0xFFF3F4F8)
val SurfaceWhite = Color(0xFFFFFFFF)
val Line = Color(0xFFDDE0EA)
val Ink = Color(0xFF14193A)
val Muted = Color(0xFF565C7C)
val OnInk = Color(0xFFB9BFDA)
val Accent = Color(0xFFF5B021)
val AccentTint = Color(0xFFFFF3D6)
val ControlOutline = Color(0xFFA9AFC6)
val Success = Color(0xFF1E6B4F)
val ErrorRed = Color(0xFFB3261E)

// Dark theme is kept (the old app had one) and derived from the ink screens (06-Focus).
private val Light = lightColorScheme(
    primary = Accent,
    onPrimary = Ink,
    primaryContainer = AccentTint,
    onPrimaryContainer = Ink,
    secondary = Ink,
    onSecondary = Color.White,
    secondaryContainer = AccentTint,
    onSecondaryContainer = Ink,
    tertiary = Success,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDF1E8),
    onTertiaryContainer = Color(0xFF0E3A2B),
    background = Ground,
    onBackground = Ink,
    surface = Ground,
    onSurface = Ink,
    surfaceVariant = SurfaceWhite,
    onSurfaceVariant = Muted,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SurfaceWhite,
    surfaceContainer = SurfaceWhite,
    surfaceContainerHigh = Ground,
    outline = ControlOutline,
    outlineVariant = Line,
    error = ErrorRed,
    onError = Color.White,
)

private val Dark = darkColorScheme(
    primary = Accent,
    onPrimary = Ink,
    primaryContainer = Color(0xFF3A3015),
    onPrimaryContainer = AccentTint,
    secondary = SurfaceWhite,
    onSecondary = Ink,
    secondaryContainer = Color(0xFF232A52),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFF7BD3AC),
    onTertiary = Ink,
    tertiaryContainer = Color(0xFF173B2E),
    onTertiaryContainer = Color(0xFFDDF1E8),
    background = Ink,
    onBackground = Color.White,
    surface = Ink,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E2548),
    onSurfaceVariant = OnInk,
    surfaceContainerLowest = Color(0xFF1E2548),
    surfaceContainerLow = Color(0xFF1E2548),
    surfaceContainer = Color(0xFF1E2548),
    surfaceContainerHigh = Color(0xFF262E55),
    outline = Color(0xFF565E8A),
    outlineVariant = Color(0xFF2A3158),
    error = Color(0xFFFF8A80),
    onError = Ink,
)

@OptIn(ExperimentalTextApi::class)
val InstrumentSans = FontFamily(
    Font(R.font.instrument_sans, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.instrument_sans, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.instrument_sans, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.instrument_sans, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

private val WaypointTypography = Typography().run {
    val base = TextStyle(fontFamily = InstrumentSans, fontFeatureSettings = "tnum")
    copy(
        displayLarge = base.copy(fontSize = 34.sp, lineHeight = 39.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.85).sp),
        displayMedium = base.copy(fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.75).sp),
        headlineLarge = base.copy(fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.75).sp),
        headlineMedium = base.copy(fontSize = 27.sp, lineHeight = 31.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.54).sp),
        headlineSmall = base.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        titleLarge = base.copy(fontSize = 20.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = base.copy(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = base.copy(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = base.copy(fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Normal),
        bodyMedium = base.copy(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
        bodySmall = base.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
        labelLarge = base.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        labelMedium = base.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        labelSmall = base.copy(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
    )
}

/** Tabular figures, so ticking numbers don't jitter. */
val Numeric = TextStyle(fontFeatureSettings = "tnum")

val SmallCaps = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)

@Composable
fun WaypointTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = WaypointTypography,
    ) {
        Surface(color = MaterialTheme.colorScheme.background, content = content)
    }
}
