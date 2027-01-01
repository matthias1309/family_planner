package de.familyplanner.android.feature.meals.domain.recipe

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.feature.meals.fakes.FakeRecipeRepository
import de.familyplanner.android.feature.meals.fakes.carbonaraSummary
import de.familyplanner.android.feature.meals.fakes.childSession
import de.familyplanner.android.feature.meals.fakes.parentSession
import de.familyplanner.android.feature.meals.fakes.quesadilla
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UseCasesTest {
    private val repository = FakeRecipeRepository()
    private val sessions = InMemorySessionStore(parentSession)
    private val cache = RecipeListCache(sessions)
    private val save = SaveRecipeUseCase(repository, cache)

    private fun input(
        name: String = "Curry",
        ingredients: String = "200 g Reis\nSalz",
        steps: String = "",
        url: String = "",
    ) = RecipeInput(name, 4, ingredients, steps, url)

    @Test
    fun `REQ-MEAL-060 search filters by name ignoring case`() {
        val all = listOf(quesadilla, carbonaraSummary)

        assertEquals(listOf(carbonaraSummary), filterRecipes(all, "  LAUCH "))
        assertEquals(listOf(quesadilla), filterRecipes(all, "quesa"))
        assertTrue(filterRecipes(all, "xyz").isEmpty())
    }

    @Test
    fun `REQ-MEAL-060 blank search shows all`() {
        val all = listOf(quesadilla, carbonaraSummary)

        assertEquals(all, filterRecipes(all, "   "))
    }

    @Test
    fun `REQ-MEAL-060 list is loaded from the repository`() =
        runTest {
            assertEquals(repository.listResult, LoadRecipesUseCase(repository, cache)())
        }

    @Test
    fun `REQ-MEAL-060 save parses ingredient lines`() =
        runTest {
            save(null, input())

            assertEquals(listOf(Ingredient("Reis", 200.0, "g"), Ingredient("Salz")), repository.created.single().ingredients)
        }

    @Test
    fun `REQ-MEAL-060 save trims steps and drops blank lines`() =
        runTest {
            save(null, input(steps = " Kochen. \n\n Essen.  "))

            assertEquals(listOf("Kochen.", "Essen."), repository.created.single().steps)
        }

    @Test
    fun `REQ-MEAL-060 empty source becomes null`() =
        runTest {
            save(null, input(url = "  "))

            assertNull(repository.created.single().sourceUrl)
        }

    @Test
    fun `REQ-MEAL-060 name is trimmed and source kept`() =
        runTest {
            save(null, input(name = "  Curry ", url = " https://www.rewe.de/rezepte/x/ "))

            val draft = repository.created.single()
            assertEquals("Curry", draft.name)
            assertEquals("https://www.rewe.de/rezepte/x/", draft.sourceUrl)
        }

    @Test
    fun `REQ-MEAL-060 invalid recipe sends no request`() =
        runTest {
            val result = save(null, input(name = " "))

            assertIs<AppError.Validation>((result as ApiResult.Failure).error)
            assertTrue(repository.created.isEmpty())
            assertTrue(repository.updated.isEmpty())
        }

    @Test
    fun `REQ-MEAL-060 existing recipe is updated`() =
        runTest {
            save("r-1", input())

            assertEquals("r-1", repository.updated.single().first)
            assertTrue(repository.created.isEmpty())
        }

    @Test
    fun `REQ-MEAL-060 delete passes the recipe id`() =
        runTest {
            DeleteRecipeUseCase(repository, cache)("r-1")

            assertEquals(listOf("r-1"), repository.deleted)
        }

    // ---- Zuordnung (ADR-0026) ----

    @Test
    fun `REQ-MEAL-092 saving categories marks the recipe as confirmed in the kept list`() =
        runTest {
            repository.listResult = ApiResult.Success(listOf(quesadilla.copy(categorized = false), carbonaraSummary))
            loadIntoCache()
            val categories = RecipeCategories(setOf(MealType.MAIN), setOf(MainIngredient.VEGETABLES))

            val result = SaveRecipeCategoriesUseCase(repository, cache)("r-2", categories)

            assertEquals(ApiResult.Success(Unit), result)
            assertEquals(listOf("r-2" to categories), repository.savedCategories)
            assertEquals(
                listOf(quesadilla.copy(categories = categories, categorized = true), carbonaraSummary),
                LoadRecipesUseCase(repository, cache).cached(),
            )
        }

    @Test
    fun `REQ-MEAL-095 confirming without diets closes the recipe`() =
        runTest {
            repository.listResult = ApiResult.Success(listOf(quesadilla.copy(dietsConfirmed = false), carbonaraSummary))
            loadIntoCache()

            SaveRecipeCategoriesUseCase(repository, cache)("r-2", RecipeCategories())

            assertEquals(true, cache.read()?.first()?.dietsConfirmed)
        }

    @Test
    fun `REQ-MEAL-095 saving a recipe confirms its diets in the kept list`() =
        runTest {
            repository.listResult = ApiResult.Success(listOf(carbonaraSummary.copy(dietsConfirmed = false)))
            loadIntoCache()

            save("r-1", input())

            assertEquals(true, cache.read()?.single()?.dietsConfirmed)
        }

    @Test
    fun `REQ-MEAL-092 failed saving leaves the kept list`() =
        runTest {
            loadIntoCache()
            repository.categoriesResult = ApiResult.Failure(AppError.Network)

            SaveRecipeCategoriesUseCase(repository, cache)("r-2", RecipeCategories(setOf(MealType.DESSERT)))

            assertEquals(listOf(quesadilla, carbonaraSummary), LoadRecipesUseCase(repository, cache).cached())
        }

    @Test
    fun `REQ-MEAL-092 recipe deleted elsewhere leaves the kept list`() =
        runTest {
            loadIntoCache()
            repository.categoriesResult = ApiResult.Failure(AppError.NotFound)

            SaveRecipeCategoriesUseCase(repository, cache)("r-2", RecipeCategories(setOf(MealType.DESSERT)))

            assertEquals(listOf(carbonaraSummary), LoadRecipesUseCase(repository, cache).cached())
        }

    @Test
    fun `REQ-MEAL-092 categories without a meal type are rejected without request`() =
        runTest {
            val result = SaveRecipeCategoriesUseCase(repository, cache)("r-2", RecipeCategories(emptySet()))

            assertTrue(result is ApiResult.Failure)
            assertTrue(repository.savedCategories.isEmpty())
        }

    // ---- Zuletzt geladene Liste (ADR-0018) ----

    private suspend fun loadIntoCache() = LoadRecipesUseCase(repository, cache)()

    @Test
    fun `REQ-MEAL-060 successful load keeps the list for the next opening`() =
        runTest {
            loadIntoCache()

            assertEquals(listOf(quesadilla, carbonaraSummary), LoadRecipesUseCase(repository, cache).cached())
        }

    @Test
    fun `REQ-MEAL-060 nothing is kept before the first load`() {
        assertNull(LoadRecipesUseCase(repository, cache).cached())
    }

    @Test
    fun `REQ-MEAL-060 failed load keeps the previous list`() =
        runTest {
            loadIntoCache()
            repository.listResult = ApiResult.Failure(AppError.Network)

            loadIntoCache()

            assertEquals(listOf(quesadilla, carbonaraSummary), cache.read())
        }

    @Test
    fun `REQ-MEAL-060 list of another member is not shown`() =
        runTest {
            loadIntoCache()

            sessions.setCurrent(childSession)

            assertNull(cache.read())
        }

    @Test
    fun `REQ-MEAL-060 load after signing out forgets the kept list`() =
        runTest {
            loadIntoCache()
            sessions.setCurrent(null)

            loadIntoCache()
            sessions.setCurrent(parentSession)

            assertNull(cache.read())
        }

    @Test
    fun `REQ-MEAL-060 list loaded for one member is not kept for the next`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            repository.listGate = gate
            val load = async { loadIntoCache() }
            runCurrent()
            sessions.setCurrent(childSession)

            gate.complete(Unit)
            load.await()

            assertNull(cache.read())
            sessions.setCurrent(parentSession)
            assertEquals(listOf(quesadilla, carbonaraSummary), cache.read())
        }

    @Test
    fun `REQ-MEAL-060 list requested before a delete does not bring the recipe back`() =
        runTest {
            loadIntoCache()
            val gate = CompletableDeferred<Unit>()
            repository.listGate = gate
            val load = async { loadIntoCache() }
            runCurrent()

            DeleteRecipeUseCase(repository, cache)("r-1")
            gate.complete(Unit)
            load.await()

            assertEquals(listOf(quesadilla), cache.read())
        }

    @Test
    fun `REQ-MEAL-060 changed recipe is updated in the kept list`() =
        runTest {
            loadIntoCache()

            save("r-1", input(name = "Lauch-Carbonara"))

            assertEquals(
                listOf(quesadilla, RecipeSummary("r-1", "Lauch-Carbonara", 4, ingredientNames = listOf("Reis", "Salz"))),
                cache.read(),
            )
        }

    @Test
    fun `REQ-MEAL-060 new recipe is added to the kept list`() =
        runTest {
            loadIntoCache()

            save(null, input())

            assertEquals(
                listOf(quesadilla, carbonaraSummary, RecipeSummary("r-new", "Curry", 4, ingredientNames = listOf("Reis", "Salz"))),
                cache.read(),
            )
        }

    @Test
    fun `REQ-MEAL-090 saving a recipe keeps its last day in the cached list`() =
        runTest {
            val day = LocalDate.parse("2026-12-01")
            repository.listResult = ApiResult.Success(listOf(carbonaraSummary.copy(lastPlannedOn = day, categorized = false)))
            loadIntoCache()
            val categories = RecipeCategories(setOf(MealType.DESSERT), setOf(MainIngredient.PASTA))

            save("r-1", input().copy(categories = categories))

            val kept = cache.read()?.single()
            assertEquals(day, kept?.lastPlannedOn)
            assertEquals(categories, kept?.categories)
            assertEquals(true, kept?.categorized)
            assertEquals(
                categories,
                repository.updated
                    .single()
                    .second.categories,
            )
        }

    @Test
    fun `REQ-MEAL-086 recipe without a meal type is rejected`() =
        runTest {
            save(null, input().copy(categories = RecipeCategories(mealTypes = emptySet())))

            assertTrue(repository.created.isEmpty())
        }

    @Test
    fun `REQ-MEAL-060 failed save leaves the kept list unchanged`() =
        runTest {
            loadIntoCache()
            repository.updateResult = ApiResult.Failure(AppError.Network)

            save("r-1", input(name = "Lauch-Carbonara"))

            assertEquals(listOf(quesadilla, carbonaraSummary), cache.read())
        }

    @Test
    fun `REQ-MEAL-060 deleted recipe is removed from the kept list`() =
        runTest {
            loadIntoCache()

            DeleteRecipeUseCase(repository, cache)("r-1")

            assertEquals(listOf(quesadilla), cache.read())
        }

    @Test
    fun `REQ-MEAL-060 recipe already deleted elsewhere is removed from the kept list`() =
        runTest {
            loadIntoCache()
            repository.deleteResult = ApiResult.Failure(AppError.NotFound)

            DeleteRecipeUseCase(repository, cache)("r-1")

            assertEquals(listOf(quesadilla), cache.read())
        }

    @Test
    fun `REQ-MEAL-060 failed delete leaves the kept list unchanged`() =
        runTest {
            loadIntoCache()
            repository.deleteResult = ApiResult.Failure(AppError.Network)

            DeleteRecipeUseCase(repository, cache)("r-1")

            assertEquals(listOf(quesadilla, carbonaraSummary), cache.read())
        }

    // ---- Notizen ----

    private val saveNote = SaveRecipeNoteUseCase(repository)
    private val deleteNote = DeleteRecipeNoteUseCase(repository)

    @Test
    fun `REQ-MEAL-065 blank note is not sent`() =
        runTest {
            val result = saveNote("r-1", "   ")

            assertIs<ApiResult.Failure>(result)
            assertTrue(repository.savedNotes.isEmpty())
        }

    @Test
    fun `REQ-MEAL-065 note is sent trimmed`() =
        runTest {
            saveNote("r-1", "  Weniger Salz \n")

            assertEquals(listOf("r-1" to "Weniger Salz"), repository.savedNotes)
        }

    @Test
    fun `REQ-MEAL-066 own note is deleted via mine`() =
        runTest {
            deleteNote("r-1", memberId = "c-1", ownMemberId = "c-1")

            assertEquals(listOf("r-1"), repository.deletedOwnNotes)
            assertTrue(repository.deletedNotes.isEmpty())
        }

    @Test
    fun `REQ-MEAL-068 foreign note is deleted via member route`() =
        runTest {
            deleteNote("r-1", memberId = "c-1", ownMemberId = "p-1")

            assertEquals(listOf("r-1" to "c-1"), repository.deletedNotes)
            assertTrue(repository.deletedOwnNotes.isEmpty())
        }

    @Test
    fun `REQ-MEAL-064 notes are ordered newest first`() {
        val older = RecipeNote("c-1", "a", Instant.parse("2026-12-02T10:00:00Z"))
        val newer = RecipeNote("p-1", "b", Instant.parse("2026-12-04T10:00:00Z"))
        val tieB = RecipeNote("b", "c", Instant.parse("2026-12-03T10:00:00Z"))
        val tieA = RecipeNote("a", "d", Instant.parse("2026-12-03T10:00:00Z"))

        assertEquals(listOf(newer, tieA, tieB, older), listOf(older, tieB, newer, tieA).newestFirst())
    }
}
