package de.familyplanner.android.feature.meals.ui

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Session
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.feature.meals.domain.recipe.Diet
import de.familyplanner.android.feature.meals.domain.recipe.MainIngredient
import de.familyplanner.android.feature.meals.domain.recipe.MealType
import de.familyplanner.android.feature.meals.domain.recipe.RecipeCategories
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSummary
import de.familyplanner.android.feature.meals.fakes.FakeRecipeRepository
import de.familyplanner.android.feature.meals.fakes.childSession
import de.familyplanner.android.feature.meals.fakes.parentSession
import de.familyplanner.android.feature.meals.fakes.recipeUseCases
import de.familyplanner.android.feature.meals.ui.recipes.RecipeCategorizeEvent
import de.familyplanner.android.feature.meals.ui.recipes.RecipeCategorizeViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecipeCategorizeViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val spaghetti = RecipeSummary("r-1", "Spaghetti", 4, categorized = false, ingredientNames = listOf("Spaghetti", "Salz"))
    private val apfelmus =
        RecipeSummary(
            "r-2",
            "apfelmus",
            4,
            categories = RecipeCategories(setOf(MealType.DESSERT)),
            categorized = false,
            ingredientNames = listOf("Äpfel"),
        )
    private val confirmed = RecipeSummary("r-3", "Bolognese", 4)
    private val repository =
        FakeRecipeRepository().apply { listResult = ApiResult.Success(listOf(spaghetti, confirmed, apfelmus)) }

    private fun viewModel(session: Session = parentSession) =
        RecipeCategorizeViewModel(InMemorySessionStore(session), recipeUseCases(repository))

    private fun RecipeCategorizeViewModel.send(event: RecipeCategorizeEvent) = apply { onEvent(event) }

    @Test
    fun `REQ-MEAL-092 queue holds only unconfirmed recipes by name`() {
        val state = viewModel().state.value

        assertEquals(listOf("apfelmus", "Spaghetti"), state.queue.map { it.name })
        assertEquals("r-2", state.current?.id)
        assertFalse(state.isLoading)
        assertFalse(state.isFinished)
    }

    @Test
    fun `REQ-MEAL-087 suggestion is preselected and marked`() {
        val state = viewModel().send(RecipeCategorizeEvent.Skip).state.value

        assertEquals(RecipeCategories(setOf(MealType.MAIN), setOf(MainIngredient.PASTA)), state.categories)
        assertTrue(state.isSuggestion)
    }

    @Test
    fun `REQ-MEAL-087 recipe without a suggestion is not marked`() {
        val state = viewModel().state.value

        assertEquals(apfelmus.categories, state.categories)
        assertFalse(state.isSuggestion)
    }

    @Test
    fun `REQ-MEAL-087 changing the main ingredient removes the mark`() {
        val viewModel = viewModel().send(RecipeCategorizeEvent.Skip)

        viewModel.onEvent(RecipeCategorizeEvent.MainIngredientToggled(MainIngredient.MEAT))

        assertEquals(setOf(MainIngredient.PASTA, MainIngredient.MEAT), viewModel.state.value.categories.mainIngredients)
        assertFalse(viewModel.state.value.isSuggestion)
    }

    @Test
    fun `REQ-MEAL-087 stored main ingredients win over the suggestion`() {
        val stored = RecipeCategories(setOf(MealType.MAIN), setOf(MainIngredient.RICE))
        repository.listResult = ApiResult.Success(listOf(spaghetti.copy(categories = stored)))

        val state = viewModel().state.value

        assertEquals(stored, state.categories)
        assertFalse(state.isSuggestion)
    }

    @Test
    fun `REQ-MEAL-092 confirm saves and shows the next recipe`() {
        val state = viewModel().send(RecipeCategorizeEvent.Confirm).state.value

        assertEquals(listOf("r-2" to apfelmus.categories), repository.savedCategories)
        assertEquals(1, state.index)
        assertEquals(1, state.saved)
        assertEquals("r-1", state.current?.id)
        assertEquals(setOf(MainIngredient.PASTA), state.categories.mainIngredients)
        assertFalse(state.isBusy)
    }

    @Test
    fun `REQ-MEAL-092 dessert without main ingredient can be confirmed`() {
        assertTrue(viewModel().state.value.canConfirm)

        viewModel().send(RecipeCategorizeEvent.Confirm)

        assertEquals(
            emptySet(),
            repository.savedCategories
                .single()
                .second.mainIngredients,
        )
    }

    @Test
    fun `REQ-MEAL-092 confirm is locked without a meal type`() {
        val viewModel = viewModel().send(RecipeCategorizeEvent.MealTypeToggled(MealType.DESSERT))

        assertFalse(viewModel.state.value.canConfirm)
        viewModel.onEvent(RecipeCategorizeEvent.Confirm)

        assertTrue(repository.savedCategories.isEmpty())
    }

    @Test
    fun `REQ-MEAL-092 skip saves nothing`() {
        val state = viewModel().send(RecipeCategorizeEvent.Skip).state.value

        assertTrue(repository.savedCategories.isEmpty())
        assertEquals("r-1", state.current?.id)
        assertEquals(0, state.saved)
    }

    @Test
    fun `REQ-MEAL-092 skipping the last recipe finishes the run`() {
        val state =
            viewModel()
                .send(RecipeCategorizeEvent.Confirm)
                .send(RecipeCategorizeEvent.Skip)
                .state.value

        assertTrue(state.isFinished)
        assertNull(state.current)
        assertEquals(1, state.saved)
        assertFalse(state.canConfirm)
    }

    @Test
    fun `REQ-MEAL-092 confirmed recipe does not come up again`() {
        viewModel().send(RecipeCategorizeEvent.Confirm)
        repository.listResult = ApiResult.Success(listOf(spaghetti, confirmed, apfelmus.copy(categorized = true)))

        assertEquals(
            listOf("r-1"),
            viewModel()
                .state.value.queue
                .map { it.id },
        )
    }

    @Test
    fun `REQ-MEAL-092 network error keeps recipe and selection`() {
        repository.categoriesResult = ApiResult.Failure(AppError.Network)
        val viewModel = viewModel().send(RecipeCategorizeEvent.MealTypeToggled(MealType.MAIN))

        viewModel.onEvent(RecipeCategorizeEvent.Confirm)

        val state = viewModel.state.value
        assertEquals(AppError.Network, state.error)
        assertEquals("r-2", state.current?.id)
        assertEquals(setOf(MealType.MAIN, MealType.DESSERT), state.categories.mealTypes)
        assertEquals(0, state.saved)
        assertTrue(state.canConfirm)

        repository.categoriesResult = ApiResult.Success(Unit)
        viewModel.onEvent(RecipeCategorizeEvent.Confirm)

        assertNull(viewModel.state.value.error)
        assertEquals(
            "r-1",
            viewModel.state.value.current
                ?.id,
        )
    }

    @Test
    fun `REQ-MEAL-092 deleted recipe is skipped`() {
        repository.categoriesResult = ApiResult.Failure(AppError.NotFound)

        val state = viewModel().send(RecipeCategorizeEvent.Confirm).state.value

        assertEquals("r-1", state.current?.id)
        assertEquals(0, state.saved)
        assertNull(state.error)
    }

    @Test
    fun `REQ-MEAL-092 double tap saves once and ignores input while saving`() {
        val gate = CompletableDeferred<Unit>()
        repository.categoriesGate = gate
        val viewModel = viewModel()

        viewModel.onEvent(RecipeCategorizeEvent.Confirm)
        viewModel.onEvent(RecipeCategorizeEvent.Confirm)
        viewModel.onEvent(RecipeCategorizeEvent.Skip)
        viewModel.onEvent(RecipeCategorizeEvent.MealTypeToggled(MealType.MAIN))

        assertTrue(viewModel.state.value.isBusy)
        assertEquals(
            "r-2",
            viewModel.state.value.current
                ?.id,
        )
        assertEquals(apfelmus.categories, viewModel.state.value.categories)

        gate.complete(Unit)

        assertEquals(1, repository.savedCategories.size)
        assertEquals(
            "r-1",
            viewModel.state.value.current
                ?.id,
        )
    }

    @Test
    fun `REQ-MEAL-092 child gets Nur für Eltern without request`() {
        val state = viewModel(childSession).send(RecipeCategorizeEvent.Retry).state.value

        assertEquals(AppError.Forbidden, state.loadError)
        assertEquals(0, repository.listCalls)
        assertFalse(state.isFinished)
    }

    @Test
    fun `REQ-MEAL-092 load error can be retried`() {
        val loaded = repository.listResult
        repository.listResult = ApiResult.Failure(AppError.Network)
        val viewModel = viewModel()
        assertEquals(AppError.Network, viewModel.state.value.loadError)
        assertFalse(viewModel.state.value.isFinished)

        repository.listResult = loaded
        viewModel.onEvent(RecipeCategorizeEvent.Retry)

        assertNull(viewModel.state.value.loadError)
        assertEquals(
            "r-2",
            viewModel.state.value.current
                ?.id,
        )
    }

    @Test
    fun `REQ-MEAL-092 retry after a successful load keeps the progress`() {
        val viewModel = viewModel().send(RecipeCategorizeEvent.Skip)

        viewModel.onEvent(RecipeCategorizeEvent.Retry)

        assertEquals(1, viewModel.state.value.index)
        assertEquals(1, repository.listCalls)
    }

    @Test
    fun `REQ-MEAL-092 a late second tap does not confirm the next recipe unseen`() {
        val viewModel = viewModel().send(RecipeCategorizeEvent.Confirm)

        assertFalse(viewModel.state.value.canConfirm)
        viewModel.onEvent(RecipeCategorizeEvent.Confirm)
        assertEquals(1, repository.savedCategories.size)

        mainDispatcher.dispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.state.value.canConfirm)
        viewModel.onEvent(RecipeCategorizeEvent.Confirm)
        assertEquals(2, repository.savedCategories.size)
    }

    @Test
    fun `REQ-MEAL-092 a double tap on skip does not confirm the next recipe unseen`() {
        val viewModel = viewModel().send(RecipeCategorizeEvent.Skip)

        assertFalse(viewModel.state.value.canConfirm)
        viewModel.onEvent(RecipeCategorizeEvent.Confirm)
        assertTrue(repository.savedCategories.isEmpty())

        mainDispatcher.dispatcher.scheduler.advanceUntilIdle()
        assertTrue(viewModel.state.value.canConfirm)
    }

    private val reviewed =
        RecipeSummary(
            "r-4",
            "Nudelsalat",
            4,
            categories = RecipeCategories(setOf(MealType.DESSERT)),
            ingredientNames = listOf("Spaghetti"),
            dietsConfirmed = false,
        )

    @Test
    fun `REQ-MEAL-095 assigned recipe without confirmed diets is in the queue`() {
        repository.listResult = ApiResult.Success(listOf(reviewed, confirmed))

        assertEquals(
            listOf("r-4"),
            viewModel()
                .state.value.queue
                .map { it.id },
        )
    }

    @Test
    fun `REQ-MEAL-095 assigned recipe gets no main ingredient suggestion`() {
        repository.listResult = ApiResult.Success(listOf(reviewed))

        val state = viewModel().state.value

        assertEquals(reviewed.categories, state.categories)
        assertFalse(state.isSuggestion)
    }

    @Test
    fun `REQ-MEAL-093 a meat suggestion removes stored vegetarian`() {
        val mince =
            spaghetti.copy(
                ingredientNames = listOf("Hackfleisch"),
                categories = RecipeCategories(diets = setOf(Diet.VEGETARIAN)),
            )
        repository.listResult = ApiResult.Success(listOf(mince))

        val state = viewModel().state.value

        assertEquals(setOf(MainIngredient.MEAT), state.categories.mainIngredients)
        assertEquals(emptySet(), state.categories.diets)
    }

    @Test
    fun `REQ-MEAL-095 confirm saves the chosen diets and keeps the mark`() {
        val viewModel = viewModel().send(RecipeCategorizeEvent.Skip)

        viewModel.onEvent(RecipeCategorizeEvent.DietToggled(Diet.GLUTEN_FREE))
        assertTrue(viewModel.state.value.isSuggestion)
        mainDispatcher.dispatcher.scheduler.advanceUntilIdle()
        viewModel.onEvent(RecipeCategorizeEvent.Confirm)

        assertEquals(
            setOf(Diet.GLUTEN_FREE),
            repository.savedCategories
                .single()
                .second.diets,
        )
    }

    @Test
    fun `REQ-MEAL-095 network error keeps the chosen diets`() {
        repository.categoriesResult = ApiResult.Failure(AppError.Network)
        val viewModel = viewModel().send(RecipeCategorizeEvent.DietToggled(Diet.VEGAN))

        viewModel.onEvent(RecipeCategorizeEvent.Confirm)

        assertEquals(AppError.Network, viewModel.state.value.error)
        assertEquals(
            setOf(Diet.VEGAN, Diet.VEGETARIAN, Diet.LACTOSE_FREE),
            viewModel.state.value.categories.diets,
        )
    }

    @Test
    fun `REQ-MEAL-095 diets are locked while saving`() {
        repository.categoriesGate = CompletableDeferred()
        val viewModel = viewModel()

        viewModel.onEvent(RecipeCategorizeEvent.Confirm)
        viewModel.onEvent(RecipeCategorizeEvent.DietToggled(Diet.VEGAN))

        assertEquals(emptySet(), viewModel.state.value.categories.diets)
    }
}
