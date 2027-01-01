package de.familyplanner.android.feature.meals.ui

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.feature.meals.domain.recipe.Diet
import de.familyplanner.android.feature.meals.domain.recipe.ImportRecipeUseCase
import de.familyplanner.android.feature.meals.domain.recipe.MainIngredient
import de.familyplanner.android.feature.meals.domain.recipe.MealType
import de.familyplanner.android.feature.meals.domain.recipe.RecipeCategories
import de.familyplanner.android.feature.meals.domain.recipe.RecipeListCache
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSort
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSummary
import de.familyplanner.android.feature.meals.fakes.FakeRecipeRepository
import de.familyplanner.android.feature.meals.fakes.FakeRecipeSource
import de.familyplanner.android.feature.meals.fakes.carbonara
import de.familyplanner.android.feature.meals.fakes.parentSession
import de.familyplanner.android.feature.meals.fakes.recipeImageUseCases
import de.familyplanner.android.feature.meals.fakes.recipeUseCases
import de.familyplanner.android.feature.meals.ui.recipe.RecipeCategoryEvent
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditArgs
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditEvent
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditViewModel
import de.familyplanner.android.feature.meals.ui.recipe.RecipeListArgs
import de.familyplanner.android.feature.meals.ui.recipes.RecipeListEvent
import de.familyplanner.android.feature.meals.ui.recipes.RecipeListViewModel
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Kategorien, Filter und Sortierung (MEAL Phase 12b). */
class RecipeCategoryViewModelsTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val recipes = FakeRecipeRepository()
    private val sessions = InMemorySessionStore(parentSession)

    private fun listViewModel(mealType: MealType? = null) =
        RecipeListViewModel(
            RecipeListArgs(mealType = mealType),
            sessions,
            recipeUseCases(recipes, RecipeListCache(sessions)),
            Clock.fixed(Instant.parse("2026-12-31T23:30:00Z"), BerlinZone),
        )

    private fun editViewModel(recipeId: String? = null) =
        RecipeEditViewModel(
            RecipeEditArgs(recipeId),
            sessions,
            recipeUseCases(recipes),
            ImportRecipeUseCase(FakeRecipeSource()),
            recipeImageUseCases(),
        )

    private val pasta =
        RecipeSummary("r-p", "Penne", 4, categories = RecipeCategories(mainIngredients = setOf(MainIngredient.PASTA)))
    private val crumble =
        RecipeSummary("r-c", "Crumble", 4, categories = RecipeCategories(mealTypes = setOf(MealType.DESSERT)))

    private fun RecipeListViewModel.visibleIds() = state.value.visible.map { it.id }

    private fun filterViewModel(mealType: MealType? = null): RecipeListViewModel {
        recipes.listResult = ApiResult.Success(listOf(crumble, pasta))
        return listViewModel(mealType)
    }

    @Test
    fun `REQ-MEAL-089 picking for the dessert preselects Nachspeise`() {
        val viewModel = filterViewModel(MealType.DESSERT)
        assertEquals(listOf("r-c"), viewModel.visibleIds())

        viewModel.onEvent(RecipeListEvent.MealTypeToggled(MealType.DESSERT))

        assertEquals(listOf("r-c", "r-p"), viewModel.visibleIds())
        assertEquals(1, recipes.listCalls)
    }

    @Test
    fun `REQ-MEAL-088 reset clears filters but keeps the query`() {
        val viewModel = filterViewModel()
        viewModel.onEvent(RecipeListEvent.QueryChanged("e"))
        viewModel.onEvent(RecipeListEvent.FilterToggled)
        viewModel.onEvent(RecipeListEvent.MainIngredientToggled(MainIngredient.PASTA))
        assertEquals(listOf("r-p"), viewModel.visibleIds())

        viewModel.onEvent(RecipeListEvent.ResetFilter)

        assertEquals("e", viewModel.state.value.query)
        assertEquals(listOf("r-c", "r-p"), viewModel.visibleIds())
        assertTrue(viewModel.state.value.showFilter)
    }

    @Test
    fun `REQ-MEAL-088 refresh keeps filter and sort`() {
        val viewModel = filterViewModel()
        viewModel.onEvent(RecipeListEvent.MealTypeToggled(MealType.MAIN))
        viewModel.onEvent(RecipeListEvent.SortToggled)

        viewModel.onEvent(RecipeListEvent.Refresh)

        assertEquals(setOf(MealType.MAIN), viewModel.state.value.filter.mealTypes)
        assertEquals(RecipeSort.LONGEST_AGO, viewModel.state.value.sort)
    }

    @Test
    fun `REQ-MEAL-090 today is the day in Berlin`() {
        assertEquals(LocalDate.parse("2027-01-01"), listViewModel().state.value.today)
    }

    private fun RecipeEditViewModel.toggle(type: MealType) = onEvent(RecipeCategoryEvent.MealTypeToggled(type))

    private fun RecipeEditViewModel.toggle(ingredient: MainIngredient) = onEvent(RecipeCategoryEvent.MainIngredientToggled(ingredient))

    private fun filledEditViewModel(ingredients: String = "500 g Spaghetti") =
        editViewModel().also {
            it.onEvent(RecipeEditEvent.NameChanged("Curry"))
            it.onEvent(RecipeEditEvent.IngredientsChanged(ingredients))
        }

    @Test
    fun `REQ-MEAL-086 without a meal type saving is disabled`() {
        val viewModel = filledEditViewModel()
        assertTrue(viewModel.state.value.canSave)

        viewModel.toggle(MealType.MAIN)

        assertFalse(viewModel.state.value.canSave)
    }

    @Test
    fun `REQ-MEAL-086 third main ingredient is ignored`() {
        val viewModel = filledEditViewModel()

        viewModel.toggle(MainIngredient.MEAT)
        viewModel.toggle(MainIngredient.RICE)
        viewModel.toggle(MainIngredient.FISH)

        assertEquals(setOf(MainIngredient.MEAT, MainIngredient.RICE), viewModel.state.value.categories.mainIngredients)
    }

    @Test
    fun `REQ-MEAL-086 import keeps chosen categories`() {
        val viewModel = editViewModel()
        viewModel.toggle(MealType.DESSERT)
        viewModel.toggle(MainIngredient.DOUGH)
        val chosen = viewModel.state.value.categories
        viewModel.onEvent(RecipeEditEvent.SourceUrlChanged("https://www.rewe.de/rezepte/x/"))

        viewModel.onEvent(RecipeEditEvent.Import)

        assertTrue(
            viewModel.state.value.name
                .startsWith("Spaghetti"),
        )
        assertEquals(chosen, viewModel.state.value.categories)
    }

    @Test
    fun `REQ-MEAL-086 existing categories are loaded into the editor`() {
        val categories = RecipeCategories(setOf(MealType.STARTER), setOf(MainIngredient.FISH))
        recipes.recipeResult = { ApiResult.Success(carbonara.copy(categories = categories)) }

        assertEquals(categories, editViewModel("r-1").state.value.categories)
    }

    @Test
    fun `REQ-MEAL-087 suggestion is only saved after accepting`() {
        val viewModel = filledEditViewModel()
        assertEquals(setOf(MainIngredient.PASTA), viewModel.state.value.suggestion)

        viewModel.onEvent(RecipeEditEvent.Save)

        assertTrue(
            recipes.created
                .single()
                .categories.mainIngredients
                .isEmpty(),
        )
    }

    @Test
    fun `REQ-MEAL-087 accepted suggestion is saved`() {
        val viewModel = filledEditViewModel()

        viewModel.onEvent(RecipeCategoryEvent.SuggestionAccepted)
        assertTrue(
            viewModel.state.value.suggestion
                .isEmpty(),
        )
        viewModel.onEvent(RecipeEditEvent.Save)

        assertEquals(
            setOf(MainIngredient.PASTA),
            recipes.created
                .single()
                .categories.mainIngredients,
        )
    }

    @Test
    fun `REQ-MEAL-087 accepting twice keeps the suggestion`() {
        val viewModel = filledEditViewModel()

        viewModel.onEvent(RecipeCategoryEvent.SuggestionAccepted)
        viewModel.onEvent(RecipeCategoryEvent.SuggestionAccepted)

        assertEquals(setOf(MainIngredient.PASTA), viewModel.state.value.categories.mainIngredients)
    }

    private fun RecipeEditViewModel.toggle(diet: Diet) = onEvent(RecipeCategoryEvent.DietToggled(diet))

    @Test
    fun `REQ-MEAL-093 chosen diets are saved`() {
        val viewModel = filledEditViewModel()

        viewModel.toggle(Diet.GLUTEN_FREE)
        viewModel.onEvent(RecipeEditEvent.Save)

        assertEquals(
            setOf(Diet.GLUTEN_FREE),
            recipes.created
                .single()
                .categories.diets,
        )
    }

    @Test
    fun `REQ-MEAL-093 accepting a meat suggestion removes vegetarian`() {
        val viewModel = filledEditViewModel("500 g Hackfleisch")
        viewModel.toggle(Diet.VEGETARIAN)

        viewModel.onEvent(RecipeCategoryEvent.SuggestionAccepted)

        assertEquals(setOf(MainIngredient.MEAT), viewModel.state.value.categories.mainIngredients)
        assertEquals(emptySet(), viewModel.state.value.categories.diets)
    }

    @Test
    fun `REQ-MEAL-093 import keeps chosen diets`() {
        val viewModel = editViewModel()
        viewModel.toggle(Diet.GLUTEN_FREE)
        viewModel.onEvent(RecipeEditEvent.SourceUrlChanged("https://www.rewe.de/rezepte/x/"))

        viewModel.onEvent(RecipeEditEvent.Import)

        assertEquals(setOf(Diet.GLUTEN_FREE), viewModel.state.value.categories.diets)
    }

    @Test
    fun `REQ-MEAL-094 vegan in the filter selects nothing else`() {
        val viewModel = filterViewModel()

        viewModel.onEvent(RecipeListEvent.DietToggled(Diet.VEGAN))

        assertEquals(setOf(Diet.VEGAN), viewModel.state.value.filter.diets)
        assertEquals(emptyList(), viewModel.visibleIds())
    }

    @Test
    fun `REQ-MEAL-094 reset clears the diets`() {
        val viewModel = filterViewModel()
        viewModel.onEvent(RecipeListEvent.DietToggled(Diet.LACTOSE_FREE))

        viewModel.onEvent(RecipeListEvent.ResetFilter)

        assertFalse(viewModel.state.value.filter.isActive)
        assertEquals(listOf("r-c", "r-p"), viewModel.visibleIds())
    }

    @Test
    fun `REQ-MEAL-095 assigned recipe without confirmed diets is counted`() {
        recipes.listResult = ApiResult.Success(listOf(crumble, pasta.copy(dietsConfirmed = false)))

        assertEquals(1, listViewModel().state.value.uncategorizedCount)
    }
}
