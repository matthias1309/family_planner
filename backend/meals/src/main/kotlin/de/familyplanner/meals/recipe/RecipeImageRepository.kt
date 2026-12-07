package de.familyplanner.meals.recipe

interface RecipeImageRepository {
    /** Null if the recipe has no image or does not exist. */
    suspend fun find(recipeId: RecipeId): RecipeImage?

    /** Inserts or replaces the image; recipe check and write happen in one transaction. */
    suspend fun save(image: RecipeImage): RecipeImageOutcome

    /** Succeeds as well if the recipe has no image. */
    suspend fun delete(recipeId: RecipeId): RecipeImageOutcome
}
