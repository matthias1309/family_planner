package de.familyplanner.android.feature.meals.ui.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.feature.meals.domain.recipe.Diet
import de.familyplanner.android.feature.meals.domain.recipe.MainIngredient
import de.familyplanner.android.feature.meals.domain.recipe.MealType
import de.familyplanner.android.feature.meals.domain.recipe.RecipeFilter
import de.familyplanner.android.feature.meals.domain.recipe.RecipeLimits
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSort
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSummary
import de.familyplanner.android.feature.meals.domain.recipe.RecipeUseCases
import de.familyplanner.android.feature.meals.domain.recipe.toggled
import de.familyplanner.android.feature.meals.domain.recipe.visibleRecipes
import de.familyplanner.android.feature.meals.ui.recipe.RecipeListArgs
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class RecipeListUiState(
    val recipes: List<RecipeSummary> = emptyList(),
    val query: String = "",
    val isLoading: Boolean = false,
    val error: AppError? = null,
    val isParent: Boolean = false,
    /** Auswahl für den Gericht-Editor: Tippen übernimmt, kein Anlegen. */
    val pick: Boolean = false,
    val filter: RecipeFilter = RecipeFilter(),
    val sort: RecipeSort = RecipeSort.NAME,
    /** Hauptzutaten aufgeklappt. */
    val showFilter: Boolean = false,
    val today: LocalDate = LocalDate.now(BerlinZone),
) {
    val visible: List<RecipeSummary> get() = visibleRecipes(recipes, query, filter, sort)
    val canCreate: Boolean get() = isParent && !pick
    val canBackfill: Boolean get() = isParent && !pick

    /** Noch nicht zugeordnete Rezepte für den Durchlauf (REQ-MEAL-092); 0 = kein Knopf. */
    val uncategorizedCount: Int get() = if (isParent && !pick) recipes.count { it.needsAssignment } else 0
}

sealed interface RecipeListEvent {
    data object Refresh : RecipeListEvent

    data class QueryChanged(
        val value: String,
    ) : RecipeListEvent

    data class MealTypeToggled(
        val type: MealType,
    ) : RecipeListEvent

    data class MainIngredientToggled(
        val ingredient: MainIngredient,
    ) : RecipeListEvent

    data class DietToggled(
        val diet: Diet,
    ) : RecipeListEvent

    data object SortToggled : RecipeListEvent

    data object FilterToggled : RecipeListEvent

    data object ResetFilter : RecipeListEvent
}

class RecipeListViewModel(
    args: RecipeListArgs,
    sessions: SessionStore,
    private val recipes: RecipeUseCases,
    private val clock: Clock = Clock.system(BerlinZone),
) : ViewModel() {
    private val _state =
        MutableStateFlow(
            RecipeListUiState(
                isParent = sessions.current?.role == Role.PARENT,
                pick = args.pick,
                filter = RecipeFilter(mealTypes = setOfNotNull(args.mealType)),
            ),
        )
    val state: StateFlow<RecipeListUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        load()
    }

    fun onEvent(event: RecipeListEvent) {
        when (event) {
            RecipeListEvent.Refresh -> load()
            is RecipeListEvent.QueryChanged -> _state.update { it.copy(query = event.value.take(RecipeLimits.QUERY_MAX)) }
            is RecipeListEvent.MealTypeToggled ->
                changeFilter { it.copy(mealTypes = it.mealTypes.toggled(event.type)) }
            is RecipeListEvent.MainIngredientToggled ->
                changeFilter { it.copy(mainIngredients = it.mainIngredients.toggled(event.ingredient)) }
            is RecipeListEvent.DietToggled -> changeFilter { it.copy(diets = it.diets.toggled(event.diet)) }
            RecipeListEvent.ResetFilter -> changeFilter { RecipeFilter() }
            RecipeListEvent.FilterToggled -> _state.update { it.copy(showFilter = !it.showFilter) }
            RecipeListEvent.SortToggled -> toggleSort()
        }
    }

    private fun changeFilter(change: (RecipeFilter) -> RecipeFilter) = _state.update { it.copy(filter = change(it.filter)) }

    private fun toggleSort() =
        _state.update {
            it.copy(sort = if (it.sort == RecipeSort.NAME) RecipeSort.LONGEST_AGO else RecipeSort.NAME)
        }

    /** Zeigt sofort den zuletzt geladenen Stand und lädt dahinter neu (ADR-0018); ein Fehler lässt die Liste stehen. */
    private fun load() {
        loadJob?.cancel()
        val cached = recipes.list.cached()
        _state.update { it.copy(isLoading = true, error = null, recipes = cached ?: it.recipes, today = LocalDate.now(clock)) }
        loadJob =
            viewModelScope.launch {
                when (val result = recipes.list()) {
                    is ApiResult.Success -> _state.update { it.copy(isLoading = false, recipes = result.data) }
                    is ApiResult.Failure -> _state.update { it.copy(isLoading = false, error = result.error) }
                }
            }
    }
}
