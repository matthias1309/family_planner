package de.familyplanner.android.feature.meals.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.feature.meals.domain.recipe.BackfillMiss
import de.familyplanner.android.feature.meals.domain.recipe.BackfillProgress
import de.familyplanner.android.feature.meals.domain.recipe.BackfillRecipeImagesUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [added] `null` = noch kein Ergebnis; [finished] = Lauf vollständig durch (nicht abgebrochen, nicht fehlgeschlagen). */
data class RecipeImageBackfillUiState(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val currentName: String? = null,
    val added: Int? = null,
    val misses: List<BackfillMiss> = emptyList(),
    val finished: Boolean = false,
    val error: AppError? = null,
)

sealed interface RecipeImageBackfillEvent {
    data object Cancel : RecipeImageBackfillEvent

    data object Retry : RecipeImageBackfillEvent
}

class RecipeImageBackfillViewModel(
    sessions: SessionStore,
    private val backfill: BackfillRecipeImagesUseCase,
) : ViewModel() {
    private val isParent = sessions.current?.role == Role.PARENT
    private val _state = MutableStateFlow(RecipeImageBackfillUiState())
    val state: StateFlow<RecipeImageBackfillUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        start()
    }

    fun onEvent(event: RecipeImageBackfillEvent) {
        when (event) {
            RecipeImageBackfillEvent.Cancel -> cancel()
            RecipeImageBackfillEvent.Retry -> start()
        }
    }

    private fun start() {
        job?.cancel()
        if (!isParent) {
            _state.value = RecipeImageBackfillUiState(error = AppError.Forbidden)
            return
        }
        _state.value = RecipeImageBackfillUiState(running = true)
        job =
            viewModelScope.launch {
                backfill().collect { progress -> _state.update { it.apply(progress) } }
            }
    }

    /** Beendet den Lauf; bereits hochgeladene Bilder bleiben (REQ-MEAL-078). */
    private fun cancel() {
        job?.cancel()
        _state.update { it.copy(running = false, currentName = null, added = it.added ?: 0) }
    }
}

private fun RecipeImageBackfillUiState.apply(progress: BackfillProgress) =
    when (progress) {
        is BackfillProgress.Running ->
            copy(running = true, done = progress.done, total = progress.total, currentName = progress.currentName, added = progress.added)
        is BackfillProgress.Finished ->
            copy(
                running = false,
                currentName = null,
                done = total,
                added = progress.added,
                misses = progress.misses,
                finished = true,
            )
        is BackfillProgress.Failed -> copy(running = false, currentName = null, added = progress.added, error = progress.error)
    }
