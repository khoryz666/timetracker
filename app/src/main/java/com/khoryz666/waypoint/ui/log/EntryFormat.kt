package com.khoryz666.waypoint.ui.log

import com.khoryz666.waypoint.domain.Lang
import com.khoryz666.waypoint.domain.MINUTE_MS
import java.util.Currency
import java.util.Locale

/** Duration copy matching the wireframes: "7 h 10 min", "45 min", "8 h". */
fun formatSpacedMinutes(totalMinutes: Long, lang: Lang): String {
    val minutes = totalMinutes.coerceAtLeast(0)
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0L -> "$rest min"
        rest == 0L -> "$hours h"
        else -> "$hours h $rest min"
    }
}

fun formatSpacedDuration(ms: Long, lang: Lang): String = formatSpacedMinutes(ms.coerceAtLeast(0) / MINUTE_MS, lang)

/** "lunch" -> "Lunch" for list labels; leaves existing casing otherwise. */
fun displayLabel(text: String?): String? =
    text?.trim()?.takeIf { it.isNotEmpty() }?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

/** Currency label matching formatMoney: "RM" for MYR, "¥" for CNY, otherwise the locale symbol. */
fun currencyDisplay(code: String, locale: Locale): String = when (code) {
    "MYR" -> "RM"
    "CNY" -> "¥"
    else -> runCatching { Currency.getInstance(code).getSymbol(locale) }.getOrDefault(code)
}
