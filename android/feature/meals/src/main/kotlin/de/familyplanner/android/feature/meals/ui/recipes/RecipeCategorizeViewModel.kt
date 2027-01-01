package de.familyplanner.android.feature.meals.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.feature.meals.domain.recipe.Diet
import de.familyplanner.android.feature.meals.domain.recipe.MainIngredient
import de.familyplanner.android.feature.meals.domain.recipe.MealType
import de.familyplanner.android.feature.meals.domain.recipe.RecipeCategories
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSummary
import de.familyplanner.android.feature.meals.domain.recipe.RecipeUseCases
import de.familyplanner.android.feature.meals.domain.recipe.suggestMainIngredients
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecipeCategorizeUiState(
    val isLoading: Boolean = false,
    /** Offene Rezepte beim Start, nach Name; bleibt während des Durchlaufs gleich. */
    val queue: List<RecipeSummary> = emptyList(),
    val index: Int = 0,
    val categories: RecipeCategories = RecipeCategories(),
    /** Die gewählte Hauptzutat ist noch der unveränderte Vorschlag. */
    val isSuggestion: Boolean = false,
    val saved: Int = 0,
    val isBusy: Boolean = false,
    /** Gerade weitergeblättert: „Bestätigen“ ist kurz gesperrt. */
    val isSettling: Boolean = false,
    val loadError: AppError? = null,
    val error: AppError? = null,
) {
    val current: RecipeSummary? get() = queue.getOrNull(index)
    val isFinished: Boolean get() = !isLoading && loadError == null && current == null
    val canConfirm: Boolean get() = current != null && !isBusy && !isSettling && categories.mealTypes.isNotEmpty()
}

sealed interface RecipeCategorizeEvent {
    data class MealTypeToggled(
        val type: MealType,
    ) : RecipeCategorizeEvent

    data class MainIngredientToggled(
        val ingredient: MainIngredient,
    ) : RecipeCategorizeEvent

    data class DietToggled(
        val diet: Diet,
    ) : RecipeCategorizeEvent

    data object Confirm : RecipeCategorizeEvent

    data object Skip : RecipeCategorizeEvent

    data object Retry : RecipeCategorizeEvent
}

/** Geht die Rezepte ohne Zuordnung oder ohne bestätigte Ernährungsform nacheinander durch (REQ-MEAL-092, -095). */
class RecipeCategorizeViewModel(
    sessions: SessionStore,
    private val recipes: RecipeUseCases,
) : ViewModel() {
    private val isParent = sessions.current?.role == Role.PARENT
    private val _state = MutableStateFlow(RecipeCategorizeUiState())
    val state: StateFlow<RecipeCategorizeUiState> = _state.asStateFlow()

    private var settleJob: Job? = null

    init {
        load()
    }

    fun onEvent(event: RecipeCategorizeEvent) {
        when (event) {
            is RecipeCategorizeEvent.MealTypeToggled -> edit { it.copy(categories = it.categories.toggled(event.type)) }
            is RecipeCategorizeEvent.MainIngredientToggled ->
                edit { it.copy(categories = it.categories.toggled(event.ingredient), isSuggestion = false) }
            is RecipeCategorizeEvent.DietToggled -> edit { it.copy(categories = it.categories.toggled(event.diet)) }
            RecipeCategorizeEvent.Confirm -> confirm()
            RecipeCategorizeEvent.Skip -> skip()
            RecipeCategorizeEvent.Retry -> if (_state.value.loadError != null) load()
        }
    }

    /** Während des Speicherns bleiben Auswahl und Rezept unverändert. */
    private fun edit(change: (RecipeCategorizeUiState) -> RecipeCategorizeUiState) = _state.update { if (it.isBusy) it else change(it) }

    private fun load() {
        if (!isParent) {
            _state.value = RecipeCategorizeUiState(loadError = AppError.Forbidden)
            return
        }
        _state.value = RecipeCategorizeUiState(isLoading = true)
        viewModelScope.launch {
            _state.value =
                when (val result = recipes.list()) {
                    is ApiResult.Success -> RecipeCategorizeUiState(queue = openRecipes(result.data)).show(0)
                    is ApiResult.Failure -> RecipeCategorizeUiState(loadError = result.error)
                }
        }
    }

    private fun confirm() {
        val before = _state.value
        val recipe = before.current?.takeIf { before.canConfirm } ?: return
        _state.value = before.copy(isBusy = true, error = null)
        viewModelScope.launch {
            val result = recipes.saveCategories(recipe.id, before.categories)
            _state.update { it.after(result) }
            if (_state.value.error == null) settle()
        }
    }

    private fun skip() {
        if (_state.value.isBusy) return
        _state.update { it.show(it.index + 1) }
        settle()
    }

    /** Ein nachgeschobener zweiter Tipp soll nicht das noch ungesehene nächste Rezept bestätigen. */
    private fun settle() {
        settleJob?.cancel()
        _state.update { it.copy(isSettling = true) }
        settleJob =
            viewModelScope.launch {
                delay(SETTLE_MILLIS)
                _state.update { it.copy(isSettling = false) }
            }
    }
}

private const val SETTLE_MILLIS = 500L

private fun openRecipes(all: List<RecipeSummary>) = all.filter { it.needsAssignment }.sortedBy { it.name.lowercase() }

/** Zeigt das Rezept an [index] mit seiner Vorauswahl (REQ-MEAL-087). */
private fun RecipeCategorizeUiState.show(index: Int): RecipeCategorizeUiState {
    val recipe = queue.getOrNull(index)
    val stored = recipe?.categories ?: RecipeCategories()
    // Schon zugeordnete Rezepte bekommen keinen Vorschlag mehr: Ohne Hauptzutat war Absicht (REQ-MEAL-095).
    val suggestion =
        if (recipe == null || recipe.categorized || stored.mainIngredients.isNotEmpty()) {
            emptySet()
        } else {
            suggestMainIngredients(recipe.ingredientNames)
        }
    return copy(
        index = index,
        categories = if (suggestion.isEmpty()) stored else stored.withMainIngredients(suggestion),
        isSuggestion = suggestion.isNotEmpty(),
        isBusy = false,
        error = null,
    )
}

private fun RecipeCategorizeUiState.after(result: ApiResult<Unit>) =
    when {
        result is ApiResult.Success -> copy(saved = saved + 1).show(index + 1)
        // Anderswo gelöscht: nichts mehr zuzuordnen.
        (result as ApiResult.Failure).error == AppError.NotFound -> show(index + 1)
        else -> copy(isBusy = false, error = result.error)
    }
