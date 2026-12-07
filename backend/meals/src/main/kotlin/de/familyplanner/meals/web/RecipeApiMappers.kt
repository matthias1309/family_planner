package de.familyplanner.meals.web

import de.familyplanner.meals.plan.Ingredient
import de.familyplanner.meals.recipe.Recipe
import de.familyplanner.meals.recipe.RecipeNote
import de.familyplanner.meals.recipe.RecipeSummary
import de.familyplanner.api.model.Ingredient as ApiIngredient
import de.familyplanner.api.model.Recipe as ApiRecipe
import de.familyplanner.api.model.RecipeNote as ApiRecipeNote
import de.familyplanner.api.model.RecipeNotes as ApiRecipeNotes
import de.familyplanner.api.model.RecipeSummary as ApiRecipeSummary

fun Ingredient.toApi() = ApiIngredient(name = name, quantity = quantity, unit = unit)

fun ApiIngredient.toDomain() = Ingredient(name, quantity, unit)

fun RecipeNote.toApi() = ApiRecipeNote(memberId = author.value, text = text, updatedAt = updatedAt.toString())

fun List<RecipeNote>.toApiNotes() = ApiRecipeNotes(notes = map { it.toApi() })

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
    )

fun RecipeSummary.toApi() = ApiRecipeSummary(id = id.value, name = name, servings = servings, imageId = imageId?.value)
