package de.familyplanner.android.feature.meals.fakes

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.feature.meals.domain.recipe.DeleteRecipeNoteUseCase
import de.familyplanner.android.feature.meals.domain.recipe.DeleteRecipeUseCase
import de.familyplanner.android.feature.meals.domain.recipe.Ingredient
import de.familyplanner.android.feature.meals.domain.recipe.LoadRecipeUseCase
import de.familyplanner.android.feature.meals.domain.recipe.LoadRecipesUseCase
import de.familyplanner.android.feature.meals.domain.recipe.Recipe
import de.familyplanner.android.feature.meals.domain.recipe.RecipeCategories
import de.familyplanner.android.feature.meals.domain.recipe.RecipeDraft
import de.familyplanner.android.feature.meals.domain.recipe.RecipeListCache
import de.familyplanner.android.feature.meals.domain.recipe.RecipeNote
import de.familyplanner.android.feature.meals.domain.recipe.RecipeRepository
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSummary
import de.familyplanner.android.feature.meals.domain.recipe.RecipeUseCases
import de.familyplanner.android.feature.meals.domain.recipe.SaveRecipeCategoriesUseCase
import de.familyplanner.android.feature.meals.domain.recipe.SaveRecipeNoteUseCase
import de.familyplanner.android.feature.meals.domain.recipe.SaveRecipeUseCase
import kotlinx.coroutines.CompletableDeferred
import java.time.Instant

val noteOfBen = RecipeNote("c-1", "Lauch vorher waschen!", Instant.parse("2026-12-02T10:00:00Z"))
val noteOfAnna = RecipeNote("p-1", "Weniger Salz nehmen", Instant.parse("2026-12-04T18:30:00Z"))

// Zutatenzeilen sind Fakten (REWE-Seite, geprüft 2026-10-18); die Schritte sind selbst formuliert.
val carbonara =
    Recipe(
        id = "r-1",
        name = "Spaghetti mit Lauch-Carbonara",
        servings = 4,
        ingredients =
            listOf(
                Ingredient("Vollkornspaghetti", 500.0, "g"),
                Ingredient("Salz"),
                Ingredient("Lauch", 2.0, "Stange(n)"),
            ),
        steps = listOf("Nudeln kochen.", "Lauch schneiden."),
        sourceUrl = "https://www.rewe.de/rezepte/spaghetti-lauch-carbonara-mit-ohne-speck/",
        createdBy = "p-1",
    )
val carbonaraSummary = RecipeSummary("r-1", "Spaghetti mit Lauch-Carbonara", 4)
val quesadilla = RecipeSummary("r-2", "Bunte Gemüse Quesadilla", 4)

class FakeRecipeRepository : RecipeRepository {
    var listResult: ApiResult<List<RecipeSummary>> = ApiResult.Success(listOf(quesadilla, carbonaraSummary))
    var recipeResult: (String) -> ApiResult<Recipe> = { ApiResult.Success(carbonara.copy(id = it)) }
    var createResult: ApiResult<Recipe>? = null
    var updateResult: ApiResult<Recipe>? = null
    var deleteResult: ApiResult<Unit> = ApiResult.Success(Unit)
    var categoriesResult: ApiResult<Unit> = ApiResult.Success(Unit)
    val savedCategories = mutableListOf<Pair<String, RecipeCategories>>()

    /** Hält das Speichern der Zuordnung zurück (Doppelklick-Test). */
    var categoriesGate: CompletableDeferred<Unit>? = null

    /** Antwort der Notiz-Aufrufe (aktuelle Liste des Rezepts). */
    var noteResult: ApiResult<List<RecipeNote>> = ApiResult.Success(emptyList())

    val savedNotes = mutableListOf<Pair<String, String>>()
    val deletedOwnNotes = mutableListOf<String>()
    val deletedNotes = mutableListOf<Pair<String, String>>()

    /** Hält das Speichern der Notiz zurück (Doppelklick-Test). */
    var noteGate: CompletableDeferred<Unit>? = null

    val requested = mutableListOf<String>()
    val created = mutableListOf<RecipeDraft>()
    val updated = mutableListOf<Pair<String, RecipeDraft>>()
    val deleted = mutableListOf<String>()
    var listCalls = 0

    /** Hält das Speichern zurück (Doppelklick-Test). */
    var createGate: CompletableDeferred<Unit>? = null

    /** Hält die Antwort der Liste zurück (gespeicherter Stand vor der Server-Antwort). */
    var listGate: CompletableDeferred<Unit>? = null

    override suspend fun list(): ApiResult<List<RecipeSummary>> {
        listCalls++
        listGate?.await()
        return listResult
    }

    /** Hält die Antwort für ein Rezept zurück (Tippen während des Ladens). */
    var recipeGate: CompletableDeferred<Unit>? = null

    override suspend fun recipe(recipeId: String): ApiResult<Recipe> {
        requested += recipeId
        recipeGate?.await()
        return recipeResult(recipeId)
    }

    override suspend fun create(draft: RecipeDraft): ApiResult<Recipe> {
        created += draft
        createGate?.await()
        return createResult ?: ApiResult.Success(draft.toRecipe("r-new"))
    }

    override suspend fun update(
        recipeId: String,
        draft: RecipeDraft,
    ): ApiResult<Recipe> {
        updated += recipeId to draft
        return updateResult ?: ApiResult.Success(draft.toRecipe(recipeId))
    }

    override suspend fun saveCategories(
        recipeId: String,
        categories: RecipeCategories,
    ): ApiResult<Unit> {
        savedCategories += recipeId to categories
        categoriesGate?.await()
        return categoriesResult
    }

    override suspend fun delete(recipeId: String): ApiResult<Unit> {
        deleted += recipeId
        return deleteResult
    }

    override suspend fun saveMyNote(
        recipeId: String,
        text: String,
    ): ApiResult<List<RecipeNote>> {
        savedNotes += recipeId to text
        noteGate?.await()
        return noteResult
    }

    override suspend fun deleteMyNote(recipeId: String): ApiResult<List<RecipeNote>> {
        deletedOwnNotes += recipeId
        return noteResult
    }

    override suspend fun deleteNote(
        recipeId: String,
        memberId: String,
    ): ApiResult<List<RecipeNote>> {
        deletedNotes += recipeId to memberId
        return noteResult
    }

    private fun RecipeDraft.toRecipe(id: String) = Recipe(id, name, servings, ingredients, steps, sourceUrl, "p-1", categories = categories)
}

fun recipeUseCases(
    repository: RecipeRepository,
    cache: RecipeListCache = RecipeListCache(InMemorySessionStore(parentSession)),
) = RecipeUseCases(
    LoadRecipesUseCase(repository, cache),
    LoadRecipeUseCase(repository),
    SaveRecipeUseCase(repository, cache),
    DeleteRecipeUseCase(repository, cache),
    SaveRecipeNoteUseCase(repository),
    DeleteRecipeNoteUseCase(repository),
    SaveRecipeCategoriesUseCase(repository, cache),
)
