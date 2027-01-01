package de.familyplanner.meals.web

import de.familyplanner.meals.plan.Ingredient
import de.familyplanner.meals.recipe.Diet
import de.familyplanner.meals.recipe.MainIngredient
import de.familyplanner.meals.recipe.MealType
import de.familyplanner.meals.recipe.Recipe
import de.familyplanner.meals.recipe.RecipeNote
import de.familyplanner.meals.recipe.RecipeSummary
import de.familyplanner.api.model.Ingredient as ApiIngredient
import de.familyplanner.api.model.Recipe as ApiRecipe
import de.familyplanner.api.model.RecipeDiet as ApiRecipeDiet
import de.familyplanner.api.model.RecipeMainIngredient as ApiRecipeMainIngredient
import de.familyplanner.api.model.RecipeMealType as ApiRecipeMealType
import de.familyplanner.api.model.RecipeNote as ApiRecipeNote
import de.familyplanner.api.model.RecipeNotes as ApiRecipeNotes
import de.familyplanner.api.model.RecipeSummary as ApiRecipeSummary

fun Ingredient.toApi() = ApiIngredient(name = name, quantity = quantity, unit = unit)

fun ApiIngredient.toDomain() = Ingredient(name, quantity, unit)

fun RecipeNote.toApi() = ApiRecipeNote(memberId = author.value, text = text, updatedAt = updatedAt.toString())

fun List<RecipeNote>.toApiNotes() = ApiRecipeNotes(notes = map { it.toApi() })

private fun List<MealType>.toApiMealTypes() = map { ApiRecipeMealType.valueOf(it.name) }

private fun List<MainIngredient>.toApiMainIngredients() = map { ApiRecipeMainIngredient.valueOf(it.name) }

private fun List<Diet>.toApiDiets() = map { ApiRecipeDiet.valueOf(it.name) }

fun List<ApiRecipeMealType>.toMealTypes() = map { MealType.valueOf(it.name) }

fun List<ApiRecipeMainIngredient>.toMainIngredients() = map { MainIngredient.valueOf(it.name) }

fun List<ApiRecipeDiet>.toDiets() = map { Diet.valueOf(it.name) }

fun Recipe.toApi(notes: List<RecipeNote>) =
    ApiRecipe(
        id = id.value,
        name = name,
        servings = servings,
        ingredients = ingredients.map { it.toApi() },
        steps = steps,
        createdBy = createdBy.value,
        sourceUrl = sourceUrl,
        notes = notes.map { it.toApi() },
        imageId = imageId?.value,
        mealTypes = categories.mealTypes.toApiMealTypes(),
        mainIngredients = categories.mainIngredients.toApiMainIngredients(),
        diets = categories.diets.toApiDiets(),
    )

fun RecipeSummary.toApi() =
    ApiRecipeSummary(
        id = id.value,
        name = name,
        servings = servings,
        imageId = imageId?.value,
        mealTypes = categories.mealTypes.toApiMealTypes(),
        mainIngredients = categories.mainIngredients.toApiMainIngredients(),
        categorized = categories.confirmed,
        diets = categories.diets.toApiDiets(),
        dietsConfirmed = categories.dietsConfirmed,
        ingredientNames = ingredientNames,
        lastPlannedOn = lastPlannedOn?.toString(),
    )
