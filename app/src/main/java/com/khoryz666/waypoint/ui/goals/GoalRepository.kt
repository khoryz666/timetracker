package com.khoryz666.waypoint.ui.goals

import androidx.room.withTransaction
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.Proof
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.AppClock
import com.khoryz666.waypoint.domain.Domain
import com.khoryz666.waypoint.domain.ProofKind
import com.khoryz666.waypoint.domain.StepPlan
import com.khoryz666.waypoint.domain.StepSplit
import com.khoryz666.waypoint.domain.TrackStatus
import com.khoryz666.waypoint.domain.UnitStatus
import com.khoryz666.waypoint.domain.markDone
import com.khoryz666.waypoint.domain.splitUnit
import java.time.LocalDate

/** Goals and steps on top of the existing tracks/units/proofs tables (slice J). */
class GoalRepository(
    private val db: AppDatabase,
    private val clock: AppClock,
    private val settings: SettingsStore,
) {
    val activeGoals = db.tracks().observeActive()

    fun observeTrack(id: Long) = db.tracks().observe(id)
    fun observeUnits(trackId: Long) = db.units().observeFor(trackId)
    fun observeDue(now: Long = clock.now()) = db.units().observeDue(now)
    fun observeProofs(stepId: Long) = db.proofs().observeForStep(stepId)

    /**
     * Creates the active goal and its steps in one transaction, first step due today.
     * Then marks onboarding complete; the caller navigates with the new id.
     */
    suspend fun createGoal(
        title: String,
        finishLine: String,
        domain: Domain,
        targetDate: LocalDate?,
        steps: List<StepPlan>,
    ): Long {
        require(steps.isNotEmpty()) { "at least one step is required" }
        val cleanFinish = finishLine.trim()
        val cleanTitle = title.trim().ifBlank { cleanFinish }
        require(cleanTitle.isNotBlank()) { "goal title is required" }
        val now = clock.now()
        val today = clock.today()
        val id = db.withTransaction {
            val trackId = db.tracks().insert(
                Track(
                    domain = domain,
                    title = cleanTitle,
                    status = TrackStatus.ACTIVE,
                    goal = cleanFinish.ifBlank { cleanTitle },
                    targetDate = targetDate,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            db.units().insertAll(
                steps.mapIndexed { index, plan ->
                    TrackUnit(
                        trackId = trackId,
                        order = index,
                        title = plan.title.trim(),
                        proof = plan.proof.trim(),
                        after = plan.after.trim(),
                        place = plan.place.trim(),
                        minutes = plan.minutes,
                        scheduledFor = if (index == 0) today else null,
                    )
                },
            )
            trackId
        }
        settings.update { it.copy(onboarded = true) }
        return id
    }

    /** Inserts a new step at the end, or updates an existing one. */
    suspend fun saveStep(step: TrackUnit) {
        require(step.title.isNotBlank()) { "step title is required" }
        val clean = step.copy(
            title = step.title.trim(),
            proof = step.proof.trim(),
            after = step.after.trim(),
            place = step.place.trim(),
        )
        if (clean.id == 0L) {
            val order = db.units().maxOrder(clean.trackId) + 1
            db.units().insert(clean.copy(order = order))
        } else {
            db.units().update(clean)
        }
    }

    suspend fun deleteStep(step: TrackUnit) = db.units().delete(step.id)

    /**
     * Splits [step] into two smaller steps, preserving route order. Later steps move down by
     * one slot and nothing is dropped. Returns the new second step id.
     */
    suspend fun splitStep(step: TrackUnit, split: StepSplit): Long = db.withTransaction {
        val existing = db.units().get(step.id) ?: step
        val (first, second) = splitUnit(existing, split)
        db.units().forTrack(existing.trackId)
            .filter { it.order > existing.order }
            .sortedByDescending { it.order }
            .forEach { db.units().update(it.copy(order = it.order + 1)) }
        db.units().update(first)
        db.units().insert(second)
    }

    /** Saves proof when provided (any one kind is enough; none is fine too) and marks the step done. */
    suspend fun completeStep(
        stepId: Long,
        kind: ProofKind?,
        value: String?,
        now: Long = clock.now(),
    ): Proof? = db.withTransaction {
        val step = db.units().get(stepId) ?: return@withTransaction null
        val clean = value?.trim().orEmpty()
        val proof = if (kind != null && clean.isNotEmpty()) {
            Proof(stepId = stepId, kind = kind, value = clean, createdAt = now)
                .also { db.proofs().insert(it) }
        } else {
            null
        }
        val updated = if (step.status == UnitStatus.DONE || step.status == UnitStatus.WEAK) {
            step.copy(doneAt = step.doneAt ?: now)
        } else {
            markDone(step, now)
        }
        db.units().update(updated)
        proof
    }
}
