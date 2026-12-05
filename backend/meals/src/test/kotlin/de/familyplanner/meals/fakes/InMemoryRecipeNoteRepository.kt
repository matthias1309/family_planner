package de.familyplanner.meals.fakes

import de.familyplanner.core.member.MemberId
import de.familyplanner.meals.recipe.RecipeId
import de.familyplanner.meals.recipe.RecipeNote
import de.familyplanner.meals.recipe.RecipeNoteOutcome
import de.familyplanner.meals.recipe.RecipeNoteRepository
import de.familyplanner.meals.recipe.RecipeRepository

class InMemoryRecipeNoteRepository(
    private val recipes: RecipeRepository,
) : RecipeNoteRepository {
    private val notes = mutableMapOf<Pair<RecipeId, MemberId>, RecipeNote>()

    override suspend fun findByRecipe(recipeId: RecipeId): List<RecipeNote>? =
        if (recipes.exists(recipeId)) notes.values.filter { it.recipeId == recipeId } else null

    override suspend fun upsert(note: RecipeNote): RecipeNoteOutcome {
        if (!recipes.exists(note.recipeId)) return RecipeNoteOutcome.RECIPE_NOT_FOUND
        notes[note.recipeId to note.author] = note
        return RecipeNoteOutcome.DONE
    }

    override suspend fun delete(
        recipeId: RecipeId,
        author: MemberId,
    ): RecipeNoteOutcome {
        if (!recipes.exists(recipeId)) return RecipeNoteOutcome.RECIPE_NOT_FOUND
        notes.remove(recipeId to author)
        return RecipeNoteOutcome.DONE
    }
}
