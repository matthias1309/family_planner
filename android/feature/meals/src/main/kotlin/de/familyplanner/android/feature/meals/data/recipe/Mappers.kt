package de.familyplanner.android.feature.meals.data.recipe

import de.familyplanner.android.feature.meals.data.mapAllOrNull
import de.familyplanner.android.feature.meals.data.parseDate
import de.familyplanner.android.feature.meals.data.parseInstant
import de.familyplanner.android.feature.meals.domain.recipe.Diet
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
import de.familyplanner.api.model.RecipeDiet as ApiRecipeDiet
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
        categories = categoriesOf(mealTypes, mainIngredients, diets),
        categorized = categorized ?: true,
        // Älterer Server ohne das Feld: Sonst käme jedes Rezept endlos wieder in den Durchgang.
        dietsConfirmed = dietsConfirmed ?: true,
        ingredientNames = ingredientNames.orEmpty(),
        lastPlannedOn = lastDay,
    ).takeIf { servings >= RecipeLimits.SERVINGS_MIN }
}

/** Fehlt das Feld (älterer Server), gilt „Hauptspeise“. */
private fun categoriesOf(
    mealTypes: List<ApiRecipeMealType>?,
    mainIngredients: List<ApiRecipeMainIngredient>?,
    diets: List<ApiRecipeDiet>?,
) = RecipeCategories(
    mealTypes =
        mealTypes
            ?.map { MealType.valueOf(it.name) }
            ?.toSet()
            .orEmpty()
            .ifEmpty { setOf(MealType.MAIN) },
    mainIngredients = mainIngredients?.map { MainIngredient.valueOf(it.name) }?.toSet().orEmpty(),
    diets = diets?.map { Diet.valueOf(it.name) }?.toSet().orEmpty(),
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
        categories = categoriesOf(mealTypes, mainIngredients, diets),
    ).takeIf { servings >= RecipeLimits.SERVINGS_MIN }
}

/** Sendet immer alle Listen; nur so bestätigt das Speichern Zuordnung und Ernährungsform (ADR-0026, -0027). */
internal fun RecipeDraft.toApi() =
    SaveRecipeRequest(
        name = name,
        servings = servings,
        ingredients = ingredients.map { it.toApi() },
        steps = steps,
        sourceUrl = sourceUrl,
        mealTypes = categories.apiMealTypes(),
        mainIngredients = categories.apiMainIngredients(),
        diets = categories.apiDiets(),
    )

internal fun RecipeCategories.toApi() = SaveRecipeCategoriesRequest(apiMealTypes(), apiMainIngredients(), apiDiets())

private fun RecipeCategories.apiMealTypes() = mealTypes.sorted().map { ApiRecipeMealType.valueOf(it.name) }

private fun RecipeCategories.apiMainIngredients() = mainIngredients.sorted().map { ApiRecipeMainIngredient.valueOf(it.name) }

private fun RecipeCategories.apiDiets() = diets.sorted().map { ApiRecipeDiet.valueOf(it.name) }
