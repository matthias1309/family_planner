package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException

/** Declared in serving order; stored by name. */
enum class MealType { STARTER, MAIN, DESSERT }

enum class MainIngredient { MEAT, FISH, PASTA, RICE, POTATOES, VEGETABLES, LEGUMES, DOUGH }

const val MAIN_INGREDIENTS_MAX = 2

/** Fixed categories of a recipe (ADR-0026); [confirmed] is false until a parent has saved them once. */
data class RecipeCategories(
    val mealTypes: List<MealType> = listOf(MealType.MAIN),
    val mainIngredients: List<MainIngredient> = emptyList(),
    val confirmed: Boolean = false,
)

/** Without duplicates and in declaration order. */
fun validatedMealTypes(values: List<MealType>): List<MealType> {
    if (values.isEmpty()) throw AppException.Validation("Bitte mindestens eine Mahlzeit wählen")
    return values.distinct().sorted()
}

/** Without duplicates and in declaration order. */
fun validatedMainIngredients(values: List<MainIngredient>): List<MainIngredient> {
    val distinct = values.distinct().sorted()
    if (distinct.size > MAIN_INGREDIENTS_MAX) throw AppException.Validation("Höchstens $MAIN_INGREDIENTS_MAX Hauptzutaten")
    return distinct
}
