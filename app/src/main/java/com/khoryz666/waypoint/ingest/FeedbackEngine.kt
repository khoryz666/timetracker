package com.khoryz666.waypoint.ingest

import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.LogEntry
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.data.Track
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.AppClock
import com.khoryz666.waypoint.domain.Grade
import com.khoryz666.waypoint.domain.LogKind
import com.khoryz666.waypoint.domain.ParseStatus
import com.khoryz666.waypoint.domain.RecallSource
import com.khoryz666.waypoint.domain.Structured
import com.khoryz666.waypoint.domain.applyGrade
import com.khoryz666.waypoint.llm.ContextBuilder
import com.khoryz666.waypoint.llm.GradeOutput
import com.khoryz666.waypoint.llm.LlmService
import com.khoryz666.waypoint.llm.Part
import com.khoryz666.waypoint.llm.QuestionsOutput

/** Recall quizzes opened from Route: due steps get a question and self-grading works offline. */
class FeedbackEngine(
    private val db: AppDatabase,
    private val llm: LlmService,
    private val context: ContextBuilder,
    private val settings: SettingsStore,
    private val clock: AppClock,
) {
    /** Opens a due revision: a recall question generated locally or with AI when enabled. */
    suspend fun openRevision(unit: TrackUnit): Long? {
        val track = db.tracks().get(unit.trackId) ?: return null
        return createRecall(track, unit, RecallSource.REVIEW, max = 1).firstOrNull()
    }

    private suspend fun createRecall(track: Track, unit: TrackUnit, source: RecallSource, max: Int): List<Long> {
        val lang = settings.current().profile.language
        val notes = db.logs().recentConfirmed(track.id, 30).filter { unit.id in it.unitIds }.joinToString("\n") { it.rawText.orEmpty() }.take(2000)
        val questions = try {
            val text = context.track(track, null, includeSummary = false) + "\n## Unit\n${unit.title}\n## The user's notes\n${notes.ifEmpty { "(none)" }}"
            llm.json("recall_question", listOf(Part.Text(text)), 300, QuestionsOutput.serializer()).questions.take(max)
        } catch (e: Exception) {
            if (source == RecallSource.REVIEW) listOf(lang.t("Explain \"${unit.title}\" from memory, without notes.")) else emptyList()
        }
        val now = clock.now()
        return questions.filter { it.isNotBlank() }.map { q ->
            db.logs().insert(
                LogEntry(
                    trackId = track.id, kind = LogKind.RECALL, occurredAt = now, createdAt = now,
                    structured = Structured.Recall(source, q, unitId = unit.id), unitIds = listOf(unit.id),
                    parseStatus = ParseStatus.CONFIRMED,
                ),
            )
        }
    }

    /** Grades an answer from memory and schedules the next revision. */
    suspend fun answerRecall(log: LogEntry, answer: String, selfGrade: Grade? = null): Structured.Recall? {
        val recall = log.structured as? Structured.Recall ?: return null
        val unit = recall.unitId?.let { db.units().get(it) }
        val graded = if (selfGrade != null) {
            recall.copy(answer = answer, grade = selfGrade)
        } else {
            val notes = unit?.let { u -> db.logs().recentConfirmed(u.trackId, 30).filter { u.id in it.unitIds && it.kind != LogKind.RECALL }.joinToString("\n") { it.rawText.orEmpty() } }.orEmpty()
            val text = "## Question\n${recall.question}\n" + (unit?.let { "## Unit\n${it.title}\n" } ?: "") + (recall.commitSha?.let { "## Commit\n$it\n" } ?: "") +
                "## The user's notes\n${notes.take(2000).ifEmpty { "(none)" }}\n## Answer\n$answer"
            val g = llm.json("recall_grade", listOf(Part.Text(text)), 300, GradeOutput.serializer())
            recall.copy(answer = answer, grade = g.grade, whatWasRight = g.whatWasRight, whatWasMissing = g.whatWasMissing, followUpQuestion = g.followUpQuestion)
        }
        db.logs().update(log.copy(structured = graded))
        if (unit != null && graded.grade != null && recall.source != RecallSource.OWNERSHIP) {
            db.units().update(applyGrade(unit, graded.grade, isReview = recall.source == RecallSource.REVIEW, now = clock.now()))
        }
        return graded
    }

    suspend fun skipRecall(log: LogEntry) {
        val recall = log.structured as? Structured.Recall ?: return
        db.logs().update(log.copy(structured = recall.copy(skipped = true)))
    }
}
