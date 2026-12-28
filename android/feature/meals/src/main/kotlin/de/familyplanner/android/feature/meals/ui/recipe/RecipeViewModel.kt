package de.familyplanner.android.feature.meals.ui.recipe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.feature.meals.domain.attendance.mondayOf
import de.familyplanner.android.feature.meals.domain.plan.Dish
import de.familyplanner.android.feature.meals.domain.plan.MealPlanRepository
import de.familyplanner.android.feature.meals.domain.plan.PlanMember
import de.familyplanner.android.feature.meals.domain.recipe.Recipe
import de.familyplanner.android.feature.meals.domain.recipe.RecipeLimits
import de.familyplanner.android.feature.meals.domain.recipe.RecipeNote
import de.familyplanner.android.feature.meals.domain.recipe.RecipeUseCases
import de.familyplanner.android.feature.meals.domain.recipe.displayText
import de.familyplanner.android.feature.meals.domain.recipe.newestFirst
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecipeUiState(
    val recipe: Recipe? = null,
    /** Zutaten des Gerichts (Anzeigetexte) und seine Portionen, wenn aus dem Plan geöffnet. */
    val dishIngredients: List<String>? = null,
    val dishServings: Int? = null,
    /** Aus dem Plan geöffnet (mit Gericht-Kontext): keine Verwaltung, auch wenn das Gericht nicht (mehr) gefunden wird. */
    val fromDish: Boolean = false,
    val isLoading: Boolean = true,
    val error: AppError? = null,
    val isParent: Boolean = false,
    val showDeleteConfirm: Boolean = false,
    val isBusy: Boolean = false,
    val actionError: AppError? = null,
    /** Gelöscht → zurück zur Liste. */
    val isDeleted: Boolean = false,
    val ownMemberId: String = "",
    /** Mitglieds-ID → Name; fehlt ein Eintrag, zeigt der Screen „Ehemaliges Mitglied“. */
    val memberNames: Map<String, String> = emptyMap(),
    val notes: List<RecipeNote> = emptyList(),
    /** `null` = nicht im Bearbeiten-Modus. */
    val noteDraft: String? = null,
    val isSavingNote: Boolean = false,
    val noteError: AppError? = null,
    /** Mitglieds-ID des Beitrags, dessen Löschen bestätigt werden soll. */
    val confirmDeleteNoteOf: String? = null,
) {
    val ownNote: RecipeNote? get() = notes.firstOrNull { it.memberId == ownMemberId }

    /** Eigene Beiträge immer, fremde nur Eltern (ADR-0019). */
    fun canDeleteNote(memberId: String): Boolean = memberId == ownMemberId || isParent

    val ingredientLines: List<String> get() = dishIngredients ?: recipe?.ingredients?.map { it.displayText() }.orEmpty()
    val servings: Int? get() = dishServings ?: recipe?.servings
    val canManage: Boolean get() = isParent && !fromDish
}

sealed interface RecipeEvent {
    data object Refresh : RecipeEvent

    data object RequestDelete : RecipeEvent

    data object CancelDelete : RecipeEvent

    data object ConfirmDelete : RecipeEvent

    data object StartNote : RecipeEvent

    data class NoteChanged(
        val text: String,
    ) : RecipeEvent

    data object SaveNote : RecipeEvent

    data object CancelNote : RecipeEvent

    data class RequestDeleteNote(
        val memberId: String,
    ) : RecipeEvent

    data object ConfirmDeleteNote : RecipeEvent

    data object CancelDeleteNote : RecipeEvent
}

/** Mengen des geöffneten Teils eines Gerichts. */
private data class DishMeasures(
    val ingredients: List<String>,
    val servings: Int,
)

private data class LoadedRecipe(
    val recipe: ApiResult<Recipe>,
    val dish: DishMeasures?,
    /** `null`, wenn die Mitglieder nicht ladbar waren: dann bleiben die bisher bekannten Namen. */
    val memberNames: Map<String, String>?,
)

class RecipeViewModel(
    private val args: RecipeViewArgs,
    sessions: SessionStore,
    private val recipes: RecipeUseCases,
    private val plan: MealPlanRepository,
) : ViewModel() {
    private val _state =
        MutableStateFlow(
            RecipeUiState(
                isParent = sessions.current?.role == Role.PARENT,
                fromDish = args.dishId != null,
                ownMemberId = sessions.current?.memberId.orEmpty(),
            ),
        )
    val state: StateFlow<RecipeUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun onEvent(event: RecipeEvent) {
        when (event) {
            RecipeEvent.Refresh -> load()
            RecipeEvent.RequestDelete -> _state.update { if (it.canManage) it.copy(showDeleteConfirm = true, actionError = null) else it }
            RecipeEvent.CancelDelete -> _state.update { it.copy(showDeleteConfirm = false) }
            RecipeEvent.ConfirmDelete -> delete()
            else -> onNoteEvent(event)
        }
    }

    private fun onNoteEvent(event: RecipeEvent) {
        when (event) {
            RecipeEvent.StartNote -> _state.update { it.copy(noteDraft = it.ownNote?.text.orEmpty(), noteError = null) }
            is RecipeEvent.NoteChanged ->
                _state.update {
                    if (it.noteDraft !=
                        null
                    ) {
                        it.copy(noteDraft = event.text.take(RecipeLimits.NOTE_MAX))
                    } else {
                        it
                    }
                }
            RecipeEvent.SaveNote -> saveNote()
            RecipeEvent.CancelNote -> _state.update { it.copy(noteDraft = null, noteError = null) }
            is RecipeEvent.RequestDeleteNote -> requestDeleteNote(event.memberId)
            RecipeEvent.ConfirmDeleteNote -> deleteNote()
            RecipeEvent.CancelDeleteNote -> _state.update { it.copy(confirmDeleteNoteOf = null) }
            else -> Unit
        }
    }

    private fun requestDeleteNote(memberId: String) =
        _state.update { if (it.canDeleteNote(memberId)) it.copy(confirmDeleteNoteOf = memberId, noteError = null) else it }

    private fun load() {
        loadJob?.cancel()
        loadJob =
            viewModelScope.launch {
                val loaded = loadRecipeAndDish()
                when (val result = loaded.recipe) {
                    is ApiResult.Success ->
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = null,
                                recipe = result.data,
                                dishIngredients = loaded.dish?.ingredients,
                                dishServings = loaded.dish?.servings,
                                // Laufendes Speichern/Löschen liefert die neuere Liste; die ältere Antwort ersetzt sie nicht.
                                notes = if (it.isSavingNote) it.notes else result.data.notes.newestFirst(),
                                memberNames = loaded.memberNames ?: it.memberNames,
                            )
                        }
                    is ApiResult.Failure -> _state.update { it.copy(isLoading = false, error = result.error) }
                }
            }
    }

    /** Das Gericht ist nur Beiwerk: Ist die Woche nicht ladbar oder das Gericht weg, zeigt die Ansicht die Rezeptmengen. */
    private suspend fun loadRecipeAndDish(): LoadedRecipe =
        coroutineScope {
            val recipe = async { recipes.load(args.recipeId) }
            val dish = async { loadDish() }
            val names = async { loadMemberNames() }
            LoadedRecipe(recipe.await(), dish.await(), names.await())
        }

    /** Namen sind Beiwerk wie das Gericht: Scheitert das Laden, bleiben die Notizen sichtbar (Fallback-Label). */
    private suspend fun loadMemberNames(): Map<String, String>? =
        (plan.members() as? ApiResult.Success)?.data?.associate { member: PlanMember -> member.id to member.name }

    private suspend fun loadDish(): DishMeasures? {
        val date = args.dishDate ?: return null
        val dishId = args.dishId ?: return null
        val week = plan.week(mondayOf(date)) as? ApiResult.Success ?: return null
        return week.data.days
            .mapNotNull { it.dish }
            .firstOrNull { it.id == dishId }
            ?.let(::measuresOf)
    }

    /** Nur wenn der geöffnete Teil noch zu diesem Rezept gehört und Portionen hat. */
    private fun measuresOf(dish: Dish): DishMeasures? {
        val course = args.course?.let { type -> dish.courses.firstOrNull { it.type == type } ?: return null }
        val recipeId = if (course == null) dish.recipeId else course.recipeId
        val servings = if (course == null) dish.servings else course.servings
        if (recipeId != args.recipeId || servings == null) return null
        return DishMeasures(course?.ingredients ?: dish.ingredients, servings)
    }

    private fun delete() {
        val current = _state.value
        if (current.isBusy || !current.canManage) return
        _state.update { it.copy(isBusy = true, showDeleteConfirm = false, actionError = null) }
        viewModelScope.launch {
            when (val result = recipes.delete(args.recipeId)) {
                is ApiResult.Success -> _state.update { it.copy(isBusy = false, isDeleted = true) }
                // Schon gelöscht (anderes Gerät): Ziel erreicht.
                is ApiResult.Failure ->
                    if (result.error == AppError.NotFound) {
                        _state.update { it.copy(isBusy = false, isDeleted = true) }
                    } else {
                        _state.update { it.copy(isBusy = false, actionError = result.error) }
                    }
            }
        }
    }

    private fun saveNote() {
        val current = _state.value
        val draft = current.noteDraft ?: return
        if (current.isSavingNote) return
        _state.update { it.copy(isSavingNote = true, noteError = null) }
        viewModelScope.launch {
            when (val result = recipes.saveNote(args.recipeId, draft)) {
                is ApiResult.Success ->
                    _state.update { it.copy(isSavingNote = false, noteDraft = null, notes = result.data.newestFirst()) }
                is ApiResult.Failure -> _state.update { it.copy(isSavingNote = false, noteError = result.error) }
            }
        }
    }

    private fun deleteNote() {
        val current = _state.value
        val memberId = current.confirmDeleteNoteOf ?: return
        if (!current.canDeleteNote(memberId) || current.isSavingNote) return
        _state.update { it.copy(isSavingNote = true, confirmDeleteNoteOf = null, noteError = null) }
        viewModelScope.launch {
            when (val result = recipes.deleteNote(args.recipeId, memberId, current.ownMemberId)) {
                is ApiResult.Success ->
                    _state.update {
                        val ownDeleted = memberId == it.ownMemberId
                        it.copy(isSavingNote = false, notes = result.data.newestFirst(), noteDraft = if (ownDeleted) null else it.noteDraft)
                    }
                is ApiResult.Failure -> _state.update { it.copy(isSavingNote = false, noteError = result.error) }
            }
        }
    }
}
