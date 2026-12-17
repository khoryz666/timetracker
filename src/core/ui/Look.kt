package com.khoryz666.waypoint.core.ui

import com.khoryz666.waypoint.core.HOUR
import com.khoryz666.waypoint.core.Kind
import com.khoryz666.waypoint.core.MINUTE

/** Colors for light and dark. */
class Look(val dark: Boolean) {
    private fun c(light: Long, dark: Long) = (if (this.dark) dark else light).toInt()
    val ground = c(0xFFF4F7F6, 0xFF101817)
    val card = c(0xFFFFFFFF, 0xFF1C2725)
    val ink = c(0xFF16211F, 0xFFF1F5F4)
    val quiet = c(0xFF55625F, 0xFFA3B1AE)
    val empty = c(0xFFE1E8E6, 0xFF26332F)
    val work = c(0xFF0F6B5C, 0xFF12786A)
    val workDeep = c(0xFF0A5347, 0xFF0B5046)
    val workText = c(0xFF0F6B5C, 0xFF5CC4B2)
    val self = 0xFFF2C14E.toInt()
    val untimed = c(0xFFF8E3AE, 0xFF8A743C)
    val sleep = c(0xFF28305E, 0xFF5560B0)
    val scroll = 0xFFE26D4F.toInt()
    val scrollText = c(0xFFB4452A, 0xFFF08F74)
    val toast = c(0xFF16211F, 0xFFF1F5F4)
    val onToast = c(0xFFFFFFFF, 0xFF16211F)
    val toastAct = c(0xFFF2C14E, 0xFF0F6B5C)
    val scrim = 0x80101817.toInt()
    val off = c(0xFF84918E, 0xFF5F6E6A)

    fun of(kind: Kind, timed: Boolean = true): Int = when (kind) {
        Kind.WORK -> work
        Kind.SELF -> if (timed) self else untimed
        Kind.SLEEP -> sleep
        Kind.SCROLL -> scroll
    }

    /** Text on a block of [kind]. */
    fun on(kind: Kind): Int = if (kind == Kind.SELF || kind == Kind.SCROLL) DARK else WHITE

    /** Work gets lighter the less there was. */
    fun shade(work: Long): Int = if (dark) when {
        work < 80 * MINUTE -> 0xFF1D3A35.toInt()
        work < 130 * MINUTE -> 0xFF1A4F46.toInt()
        work < 3 * HOUR -> 0xFF156558.toInt()
        else -> 0xFF1F8F7C.toInt()
    } else when {
        work < 80 * MINUTE -> 0xFFCFE3DE.toInt()
        work < 130 * MINUTE -> 0xFF7FB5AA.toInt()
        work < 3 * HOUR -> 0xFF2C7C6E.toInt()
        else -> this.work
    }

    companion object {
        const val DARK = 0xFF16211F.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
    }
}

/** Times and lengths in as few characters as possible. */
class Say(private val zone: java.time.ZoneId, private val clock24: Boolean) {
    fun length(ms: Long): String {
        val m = Math.floorDiv(ms, MINUTE)
        val h = m / 60
        return when {
            h == 0L -> "${m}m"
            m % 60 == 0L || h >= 100 -> "${h}h"
            else -> "${h}h ${m % 60}m"
        }
    }

    fun clock(t: Long): String = java.time.Instant.ofEpochMilli(t).atZone(zone).let { clock(it.hour * 60 + it.minute) }

    fun clock(minute: Int): String {
        val h = minute / 60
        val m = "%02d".format(java.util.Locale.ROOT, minute % 60)
        return if (clock24) "$h:$m" else "${(h + 11) % 12 + 1}:$m ${if (h < 12) "am" else "pm"}"
    }

    /** A label under the day strip. */
    fun hour(h: Int): String = when {
        clock24 -> "$h:00"
        h == 12 -> "Noon"
        else -> "${(h + 11) % 12 + 1} ${if (h < 12) "am" else "pm"}"
    }
}
