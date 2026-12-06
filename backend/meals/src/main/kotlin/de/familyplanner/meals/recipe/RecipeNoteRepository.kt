package de.familyplanner.meals.recipe

import de.familyplanner.core.member.MemberId

interface RecipeNoteRepository {
    /** Notes of the recipe, unordered; null if the recipe does not exist. Read in one transaction. */
    suspend fun findByRecipe(recipeId: RecipeId): List<RecipeNote>?

    /** Inserts or replaces the author's note atomically with the recipe-exists check. */
    suspend fun upsert(note: RecipeNote): RecipeNoteOutcome

    /** Deletes the author's note if present (idempotent) atomically with the recipe-exists check. */
    suspend fun delete(
        recipeId: RecipeId,
        author: MemberId,
    ): RecipeNoteOutcome
}
