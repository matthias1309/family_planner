package de.familyplanner.android.feature.meals.data.recipe

import de.familyplanner.android.feature.meals.data.mapAllOrNull
import de.familyplanner.android.feature.meals.data.parseDate
import de.familyplanner.android.feature.meals.data.parseInstant
import de.familyplanner.android.feature.meals.domain.recipe.Ingredient
import de.familyplanner.android.feature.meals.domain.recipe.MainIngredient
import de.familyplanner.android.feature.meals.domain.recipe.MealType
import de.familyplanner.android.feature.meals.domain.recipe.Recipe
import de.familyplanner.android.feature.meals.domain.recipe.RecipeCategories
import de.familyplanner.android.feature.meals.domain.recipe.RecipeDraft
import de.familyplanner.android.feature.meals.domain.recipe.RecipeLimits
import de.familyplanner.android.feature.meals.domain.recipe.RecipeNote
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSummary
import de.familyplanner.api.model.SaveRecipeCategoriesRequest
import de.familyplanner.api.model.SaveRecipeRequest
import de.familyplanner.api.model.Ingredient as ApiIngredient
import de.familyplanner.api.model.Recipe as ApiRecipe
import de.familyplanner.api.model.RecipeMainIngredient as ApiRecipeMainIngredient
import de.familyplanner.api.model.RecipeMealType as ApiRecipeMealType
import de.familyplanner.api.model.RecipeNote as ApiRecipeNote
import de.familyplanner.api.model.RecipeSummary as ApiRecipeSummary

internal fun ApiIngredient.toDomain() = Ingredient(name, quantity, unit)

internal fun Ingredient.toApi() = ApiIngredient(name, quantity, unit)

/** `null` bei unlesbaren Daten (Portionen < 1): Serverfehler statt Absturz. */
internal fun ApiRecipeSummary.toDomain(): RecipeSummary? {
    val lastDay = parseDate(lastPlannedOn)
    if (lastPlannedOn != null && lastDay == null) return null
    return RecipeSummary(
        id = id,
        name = name,
        servings = servings,
        imageId = imageId,
        categories = categoriesOf(mealTypes, mainIngredients),
        categorized = categorized ?: true,
        ingredientNames = ingredientNames.orEmpty(),
        lastPlannedOn = lastDay,
    ).takeIf { servings >= RecipeLimits.SERVINGS_MIN }
}

/** Fehlt das Feld (älterer Server), gilt „Hauptspeise“. */
private fun categoriesOf(
    mealTypes: List<ApiRecipeMealType>?,
    mainIngredients: List<ApiRecipeMainIngredient>?,
) = RecipeCategories(
    mealTypes =
        mealTypes
            ?.map { MealType.valueOf(it.name) }
            ?.toSet()
            .orEmpty()
            .ifEmpty { setOf(MealType.MAIN) },
    mainIngredients = mainIngredients?.map { MainIngredient.valueOf(it.name) }?.toSet().orEmpty(),
)

/** `null` bei unlesbarer Zeit: Serverfehler statt Absturz. */
internal fun ApiRecipeNote.toDomain(): RecipeNote? = parseInstant(updatedAt)?.let { RecipeNote(memberId, text, it) }

internal fun List<ApiRecipeNote>.toDomainNotes(): List<RecipeNote>? = mapAllOrNull { it.toDomain() }

internal fun ApiRecipe.toDomain(): Recipe? {
    val domainNotes = notes.toDomainNotes() ?: return null
    return Recipe(
        id = id,
        name = name,
        servings = servings,
        ingredients = ingredients.map { it.toDomain() },
        steps = steps,
        sourceUrl = sourceUrl,
        createdBy = createdBy,
        notes = domainNotes,
        imageId = imageId,
        categories = categoriesOf(mealTypes, mainIngredients),
    ).takeIf { servings >= RecipeLimits.SERVINGS_MIN }
}

/** Sendet immer beide Listen; nur so bestätigt das Speichern die Zuordnung (ADR-0026). */
internal fun RecipeDraft.toApi() =
    SaveRecipeRequest(
        name = name,
        servings = servings,
        ingredients = ingredients.map { it.toApi() },
        steps = steps,
        sourceUrl = sourceUrl,
        mealTypes = categories.apiMealTypes(),
        mainIngredients = categories.apiMainIngredients(),
    )

internal fun RecipeCategories.toApi() = SaveRecipeCategoriesRequest(apiMealTypes(), apiMainIngredients())

private fun RecipeCategories.apiMealTypes() = mealTypes.sorted().map { ApiRecipeMealType.valueOf(it.name) }

private fun RecipeCategories.apiMainIngredients() = mainIngredients.sorted().map { ApiRecipeMainIngredient.valueOf(it.name) }
