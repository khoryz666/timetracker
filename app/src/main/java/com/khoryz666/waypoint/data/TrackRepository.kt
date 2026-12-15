package com.khoryz666.waypoint.data

import com.khoryz666.waypoint.domain.AppClock

/** Read access to goals for the screens that only observe them. */
class TrackRepository(private val db: AppDatabase, @Suppress("unused") private val clock: AppClock) {
    val all = db.tracks().observeAll()
    val active = db.tracks().observeActive()

    fun observe(id: Long) = db.tracks().observe(id)
}
