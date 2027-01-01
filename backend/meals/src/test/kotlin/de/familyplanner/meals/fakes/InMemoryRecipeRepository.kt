package de.familyplanner.meals.fakes

import de.familyplanner.meals.recipe.Recipe
import de.familyplanner.meals.recipe.RecipeCategories
import de.familyplanner.meals.recipe.RecipeId
import de.familyplanner.meals.recipe.RecipeRepository
import de.familyplanner.meals.recipe.RecipeSaveOutcome
import de.familyplanner.meals.recipe.RecipeSummary
import de.familyplanner.meals.recipe.nameKey
import java.time.Instant
import java.time.LocalDate

class InMemoryRecipeRepository : RecipeRepository {
    private val recipes = mutableMapOf<RecipeId, Recipe>()

    /** The day passed to the last list call. */
    var requestedToday: LocalDate? = null
        private set

    /** Knows no meal plan, so `lastPlannedOn` stays null. */
    override suspend fun findAllSummaries(today: LocalDate): List<RecipeSummary> {
        requestedToday = today
        return recipes.values.map { recipe ->
            RecipeSummary(
                recipe.id,
                recipe.name,
                recipe.servings,
                categories = recipe.categories,
                ingredientNames = recipe.ingredients.map { it.name },
            )
        }
    }

    override suspend fun saveCategories(
        id: RecipeId,
        at: Instant,
        change: (RecipeCategories) -> RecipeCategories,
    ): Boolean {
        val existing = recipes[id] ?: return false
        recipes[id] = existing.copy(categories = change(existing.categories))
        return true
    }

    override suspend fun findById(id: RecipeId): Recipe? = recipes[id]

    override suspend fun exists(id: RecipeId): Boolean = id in recipes

    override suspend fun createIfNameFree(
        recipe: Recipe,
        at: Instant,
    ): RecipeSaveOutcome {
        if (nameTaken(recipe)) return RecipeSaveOutcome.NAME_TAKEN
        recipes[recipe.id] = recipe
        return RecipeSaveOutcome.SAVED
    }

    override suspend fun updateIfNameFree(
        recipe: Recipe,
        at: Instant,
    ): RecipeSaveOutcome {
        val existing = recipes[recipe.id] ?: return RecipeSaveOutcome.NOT_FOUND
        if (nameTaken(recipe)) return RecipeSaveOutcome.NAME_TAKEN
        recipes[recipe.id] = recipe.copy(createdBy = existing.createdBy)
        return RecipeSaveOutcome.SAVED
    }

    override suspend fun delete(id: RecipeId): Boolean = recipes.remove(id) != null

    private fun nameTaken(recipe: Recipe) = recipes.values.any { it.id != recipe.id && nameKey(it.name) == nameKey(recipe.name) }
}
