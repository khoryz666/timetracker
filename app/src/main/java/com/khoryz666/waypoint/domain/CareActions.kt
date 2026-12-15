package com.khoryz666.waypoint.domain

import androidx.room.withTransaction
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.PrivateNote
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.data.TrackUnit
import kotlinx.coroutines.flow.Flow

/** Hard day and evening check-in actions that touch Room or settings (slice K). */
class CareRepository(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val clock: AppClock,
) {
    val privateNotes: Flow<List<PrivateNote>> = db.privateNotes().observeAll()

    /** Saves the hard day note only on this phone; it has no network path. */
    suspend fun savePrivateNote(text: String): Long {
        val clean = text.trim()
        require(clean.isNotEmpty()) { "note is empty" }
        return db.privateNotes().insert(PrivateNote(text = clean, createdAt = clock.now()))
    }

    /** "Rest today": the current open step moves to tomorrow with no status or date penalty. */
    suspend fun restToday(): Long? {
        val goal = db.tracks().active().firstOrNull() ?: return null
        val step = currentStep(db.units().forTrack(goal.id)) ?: return null
        moveStepToTomorrow(step.id)
        return step.id
    }

    /** Moves one step to tomorrow (scheduledFor = today + 1) without marking it done or late. */
    suspend fun moveStepToTomorrow(stepId: Long): Boolean = db.withTransaction {
        val step = db.units().get(stepId) ?: return@withTransaction false
        db.units().update(step.copy(scheduledFor = clock.today().plusDays(1)))
        true
    }

    suspend fun saveTrustedContact(name: String?, number: String?) {
        val cleanName = name?.trim()?.takeIf { it.isNotEmpty() }
        val cleanNumber = number?.trim()?.takeIf { it.isNotEmpty() }
        settings.update { it.copy(trustedContactName = cleanName, trustedContactNumber = cleanNumber) }
    }

    suspend fun currentOpenStep(): TrackUnit? {
        val goal = db.tracks().active().firstOrNull() ?: return null
        return currentStep(db.units().forTrack(goal.id))
    }
}
