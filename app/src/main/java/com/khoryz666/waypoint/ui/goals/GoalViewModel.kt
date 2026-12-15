package com.khoryz666.waypoint.ui.goals

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khoryz666.waypoint.AppContainer
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.data.TrackUnit
import com.khoryz666.waypoint.domain.GoalTemplates
import com.khoryz666.waypoint.domain.ProofKind
import com.khoryz666.waypoint.domain.StepPlan
import com.khoryz666.waypoint.domain.StepSplit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Screen state for goals, steps, proof and splitting (slice J). */
class GoalViewModel(private val c: AppContainer) : ViewModel() {
    val repo = GoalRepository(c.db, c.clock, c.settings)
    val settings = c.settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())
    val busy = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)

    fun createGoal(
        goalTitle: String,
        finishLine: String,
        targetDate: LocalDate?,
        steps: List<StepPlan>,
        onCreated: (Long) -> Unit,
    ) = viewModelScope.launch {
        busy.value = true
        error.value = null
        runCatching {
            repo.createGoal(
                title = goalTitle,
                finishLine = finishLine,
                domain = GoalTemplates.domainFor("$goalTitle $finishLine"),
                targetDate = targetDate,
                steps = steps,
            )
        }.onSuccess(onCreated).onFailure { error.value = it.message }
        busy.value = false
    }

    fun saveStep(step: TrackUnit, onSaved: () -> Unit = {}) = viewModelScope.launch {
        error.value = null
        runCatching { repo.saveStep(step) }.onSuccess { onSaved() }.onFailure { error.value = it.message }
    }

    fun deleteStep(step: TrackUnit) = viewModelScope.launch {
        error.value = null
        runCatching { repo.deleteStep(step) }.onFailure { error.value = it.message }
    }

    fun splitStep(step: TrackUnit, split: StepSplit, onSplit: () -> Unit = {}) = viewModelScope.launch {
        error.value = null
        runCatching { repo.splitStep(step, split) }.onSuccess { onSplit() }.onFailure { error.value = it.message }
    }

    fun completeStep(
        stepId: Long,
        kind: ProofKind?,
        value: String?,
        onDone: () -> Unit,
    ) = viewModelScope.launch {
        busy.value = true
        error.value = null
        runCatching { repo.completeStep(stepId, kind, value) }
            .onSuccess { onDone() }
            .onFailure { error.value = it.message }
        busy.value = false
    }

    /** Copies a picked or captured photo into app-private storage. */
    fun savePhoto(uri: Uri, onSaved: (String?) -> Unit) = viewModelScope.launch {
        val path = withContext(Dispatchers.IO) { c.images.import(uri) }
        onSaved(path)
    }

    /** Copies a picked file into app-private storage. */
    fun saveFile(uri: Uri, onSaved: (String?) -> Unit) = viewModelScope.launch {
        val path = withContext(Dispatchers.IO) { ProofFiles.copy(c.appContext, uri) }
        onSaved(path)
    }
}
