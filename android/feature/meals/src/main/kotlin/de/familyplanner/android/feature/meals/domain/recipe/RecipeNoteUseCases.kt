package de.familyplanner.android.feature.meals.domain.recipe

import de.familyplanner.android.core.data.ApiResult

/** Prüft wie der Server und speichert getrimmt (REQ-MEAL-065). */
class SaveRecipeNoteUseCase(
    private val repository: RecipeRepository,
) {
    suspend operator fun invoke(
        recipeId: String,
        text: String,
    ): ApiResult<List<RecipeNote>> {
        validateNote(text)?.let { return it }
        return repository.saveMyNote(recipeId, text.trim())
    }
}

/** Eigener Beitrag über „mine“, fremder über die Moderations-Route (ADR-0019). */
class DeleteRecipeNoteUseCase(
    private val repository: RecipeRepository,
) {
    suspend operator fun invoke(
        recipeId: String,
        memberId: String,
        ownMemberId: String,
    ): ApiResult<List<RecipeNote>> =
        if (memberId == ownMemberId) repository.deleteMyNote(recipeId) else repository.deleteNote(recipeId, memberId)
}

/** Zuletzt geändert zuerst, bei Gleichstand nach Mitglieds-ID (wie der Server). */
fun List<RecipeNote>.newestFirst(): List<RecipeNote> = sortedWith(compareByDescending<RecipeNote> { it.updatedAt }.thenBy { it.memberId })
