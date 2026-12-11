package de.familyplanner.android.feature.meals.ui

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.feature.meals.domain.recipe.BackfillFailure
import de.familyplanner.android.feature.meals.domain.recipe.BackfillRecipeImagesUseCase
import de.familyplanner.android.feature.meals.domain.recipe.LoadRecipeUseCase
import de.familyplanner.android.feature.meals.domain.recipe.LoadRecipesUseCase
import de.familyplanner.android.feature.meals.domain.recipe.PrepareRecipeImageUseCase
import de.familyplanner.android.feature.meals.domain.recipe.RecipeListCache
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSource
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSummary
import de.familyplanner.android.feature.meals.domain.recipe.SetRecipeImageUseCase
import de.familyplanner.android.feature.meals.domain.recipe.SourceResult
import de.familyplanner.android.feature.meals.fakes.FakeImageDownloader
import de.familyplanner.android.feature.meals.fakes.FakeImageShrinker
import de.familyplanner.android.feature.meals.fakes.FakeLocalPhotos
import de.familyplanner.android.feature.meals.fakes.FakeRecipeImageRepository
import de.familyplanner.android.feature.meals.fakes.FakeRecipeRepository
import de.familyplanner.android.feature.meals.fakes.carbonara
import de.familyplanner.android.feature.meals.fakes.carbonaraSource
import de.familyplanner.android.feature.meals.fakes.childSession
import de.familyplanner.android.feature.meals.fakes.parentSession
import de.familyplanner.android.feature.meals.ui.recipes.RecipeImageBackfillEvent
import de.familyplanner.android.feature.meals.ui.recipes.RecipeImageBackfillViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecipeImageBackfillViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val recipes = FakeRecipeRepository()
    private val images = FakeRecipeImageRepository()
    private val gate = CompletableDeferred<Unit>()

    /** Der zweite Seitenabruf wartet auf [gate]; so lässt sich mitten im Lauf abbrechen. */
    private var reads = 0
    private val source =
        object : RecipeSource {
            override suspend fun read(url: String): SourceResult {
                if (++reads == 2) gate.await()
                return SourceResult.Found(carbonaraSource.copy(imageUrl = "$url/bild.jpg"))
            }
        }

    init {
        recipes.listResult =
            ApiResult.Success(listOf("A", "B", "C").map { RecipeSummary("r-$it", it, 4) })
        recipes.recipeResult = { ApiResult.Success(carbonara.copy(id = it, sourceUrl = "https://a/$it")) }
    }

    private fun viewModel(session: de.familyplanner.android.core.data.session.Session = parentSession): RecipeImageBackfillViewModel {
        val cache = RecipeListCache(InMemorySessionStore(session))
        val useCase =
            BackfillRecipeImagesUseCase(
                LoadRecipesUseCase(recipes, cache),
                LoadRecipeUseCase(recipes),
                source,
                PrepareRecipeImageUseCase(FakeImageDownloader(), FakeImageShrinker(), FakeLocalPhotos()),
                SetRecipeImageUseCase(images, cache),
            )
        return RecipeImageBackfillViewModel(InMemorySessionStore(session), useCase)
    }

    @Test
    fun `REQ-MEAL-078 run starts on open and ends with the number of added images`() {
        gate.complete(Unit)

        val state = viewModel().state.value

        assertFalse(state.running)
        assertTrue(state.finished)
        assertEquals(3, state.added)
        assertEquals(3, state.done)
        assertTrue(state.misses.isEmpty())
    }

    @Test
    fun `REQ-MEAL-078 running state shows progress and the current recipe`() {
        val state = viewModel().state.value

        assertTrue(state.running)
        assertEquals(1, state.done)
        assertEquals(3, state.total)
        assertEquals("B", state.currentName)
    }

    @Test
    fun `REQ-MEAL-078 cancel stops further uploads and keeps what was uploaded`() {
        val viewModel = viewModel()

        viewModel.onEvent(RecipeImageBackfillEvent.Cancel)
        gate.complete(Unit)

        val state = viewModel.state.value
        assertFalse(state.running)
        assertFalse(state.finished)
        assertEquals(1, state.added)
        assertEquals(listOf("r-A"), images.uploaded.map { it.first })
    }

    @Test
    fun `REQ-MEAL-079 retry starts a new run`() {
        gate.complete(Unit)
        val viewModel = viewModel()
        recipes.listResult = ApiResult.Success(listOf(RecipeSummary("r-X", "X", 4)))

        viewModel.onEvent(RecipeImageBackfillEvent.Retry)

        assertEquals(1, viewModel.state.value.added)
        assertEquals("r-X", images.uploaded.last().first)
    }

    @Test
    fun `REQ-MEAL-079 misses are listed with their reason`() {
        recipes.recipeResult = { ApiResult.Success(carbonara.copy(id = it, sourceUrl = null)) }

        val state = viewModel().state.value

        assertEquals(3, state.misses.size)
        assertTrue(state.misses.all { it.reason == BackfillFailure.NO_SOURCE })
        assertEquals(0, state.added)
    }

    @Test
    fun `REQ-MEAL-078 child is forbidden and nothing is fetched`() {
        val state = viewModel(childSession).state.value

        assertEquals(AppError.Forbidden, state.error)
        assertFalse(state.running)
        assertEquals(0, reads)
        assertNull(state.added)
    }

    @Test
    fun `REQ-MEAL-078 lost connection ends the run with an error and keeps the count`() {
        gate.complete(Unit)
        images.uploadResult = ApiResult.Failure(AppError.Network)

        val state = viewModel().state.value

        assertEquals(AppError.Network, state.error)
        assertFalse(state.running)
        assertFalse(state.finished)
        assertEquals(0, state.added)
    }
}
