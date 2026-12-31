package de.familyplanner.android.feature.meals.domain.recipe

import de.familyplanner.android.core.data.ApiResult

interface RecipeRepository {
    suspend fun list(): ApiResult<List<RecipeSummary>>

    suspend fun recipe(recipeId: String): ApiResult<Recipe>

    suspend fun create(draft: RecipeDraft): ApiResult<Recipe>

    suspend fun update(
        recipeId: String,
        draft: RecipeDraft,
    ): ApiResult<Recipe>

    suspend fun delete(recipeId: String): ApiResult<Unit>

    /** Ändert nur Mahlzeit und Hauptzutat (ADR-0026). */
    suspend fun saveCategories(
        recipeId: String,
        categories: RecipeCategories,
    ): ApiResult<Unit>

    /** Antwort ist jeweils die aktuelle Notizliste des Rezepts (ADR-0019). */
    suspend fun saveMyNote(
        recipeId: String,
        text: String,
    ): ApiResult<List<RecipeNote>>

    suspend fun deleteMyNote(recipeId: String): ApiResult<List<RecipeNote>>

    suspend fun deleteNote(
        recipeId: String,
        memberId: String,
    ): ApiResult<List<RecipeNote>>
}
