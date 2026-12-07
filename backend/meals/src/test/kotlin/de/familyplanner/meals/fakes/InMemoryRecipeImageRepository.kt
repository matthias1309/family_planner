package de.familyplanner.meals.fakes

import de.familyplanner.meals.recipe.RecipeId
import de.familyplanner.meals.recipe.RecipeImage
import de.familyplanner.meals.recipe.RecipeImageOutcome
import de.familyplanner.meals.recipe.RecipeImageRepository
import de.familyplanner.meals.recipe.RecipeRepository

class InMemoryRecipeImageRepository(
    private val recipes: RecipeRepository,
) : RecipeImageRepository {
    private val images = mutableMapOf<RecipeId, RecipeImage>()

    override suspend fun find(recipeId: RecipeId): RecipeImage? = images[recipeId]

    override suspend fun save(image: RecipeImage): RecipeImageOutcome {
        if (!recipes.exists(image.recipeId)) return RecipeImageOutcome.RECIPE_NOT_FOUND
        images[image.recipeId] = image
        return RecipeImageOutcome.DONE
    }

    override suspend fun delete(recipeId: RecipeId): RecipeImageOutcome {
        if (!recipes.exists(recipeId)) return RecipeImageOutcome.RECIPE_NOT_FOUND
        images.remove(recipeId)
        return RecipeImageOutcome.DONE
    }
}
