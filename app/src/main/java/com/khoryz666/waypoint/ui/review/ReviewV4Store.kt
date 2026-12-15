package com.khoryz666.waypoint.ui.review

import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.Review
import com.khoryz666.waypoint.domain.AppClock
import com.khoryz666.waypoint.domain.ReviewDraft
import com.khoryz666.waypoint.domain.ReviewPeriod
import com.khoryz666.waypoint.domain.ReviewSource
import java.time.LocalDate

/** Saves and reloads one weekly review row in Room's reviews table. */
class ReviewV4Store(
    private val db: AppDatabase,
    private val clock: AppClock,
) {
    suspend fun findWeek(start: LocalDate): Review? = db.reviews().find(ReviewPeriod.WEEK, start)

    suspend fun saveWeek(
        start: LocalDate,
        end: LocalDate,
        stats: String,
        draft: ReviewDraft,
        writtenBy: ReviewSource,
        thinMessage: String,
    ): Review {
        val existing = findWeek(start)
        val thin = draft.thin || (draft.whatWorked.isBlank() && draft.whatGotInWay.isBlank() && draft.change.isBlank())
        val clean = if (thin) ReviewDraft(thin = true) else draft.copy(
            whatWorked = draft.whatWorked.trim(),
            whatGotInWay = draft.whatGotInWay.trim(),
            change = draft.change.trim(),
        )
        val narrative = if (thin) {
            thinMessage
        } else {
            listOf(clean.whatWorked, clean.whatGotInWay, clean.change).filter { it.isNotBlank() }.joinToString("\n\n")
        }
        val review = Review(
            id = existing?.id ?: 0,
            period = ReviewPeriod.WEEK,
            start = start,
            end = end,
            stats = stats.ifBlank { existing?.stats ?: "{}" },
            narrative = narrative,
            oneThingToFix = clean.change,
            submittedAt = clock.now(),
            writtenBy = writtenBy,
            whatWorked = clean.whatWorked,
            whatGotInWay = clean.whatGotInWay,
            change = clean.change,
        )
        val id = db.reviews().upsert(review)
        return review.copy(id = if (review.id == 0L) id else review.id)
    }
}
