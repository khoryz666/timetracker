package com.khoryz666.waypoint.domain

/** The app ships in English only; stored old language tags read back as English. */
enum class Lang(val tag: String) {
    EN("en");

    fun t(en: String): String = en

    companion object {
        fun of(@Suppress("UNUSED_PARAMETER") tag: String?): Lang = EN
    }
}
