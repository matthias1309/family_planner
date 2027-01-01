package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException

/** Declared in serving order; stored by name. */
enum class MealType { STARTER, MAIN, DESSERT }

enum class MainIngredient { MEAT, FISH, PASTA, RICE, POTATOES, VEGETABLES, LEGUMES, DOUGH }

/** Declared in display order; stored by name. A missing value means "not checked", never "contains" (ADR-0027). */
enum class Diet { VEGETARIAN, VEGAN, LACTOSE_FREE, GLUTEN_FREE }

const val MAIN_INGREDIENTS_MAX = 2

private val IMPLIED_BY_VEGAN = listOf(Diet.VEGETARIAN, Diet.LACTOSE_FREE)
private val MEAT_OR_FISH = setOf(MainIngredient.MEAT, MainIngredient.FISH)

/**
 * Fixed categories of a recipe (ADR-0026, ADR-0027); [confirmed] and [dietsConfirmed] are false until a parent has saved
 * meal types or diets once.
 */
data class RecipeCategories(
    val mealTypes: List<MealType> = listOf(MealType.MAIN),
    val mainIngredients: List<MainIngredient> = emptyList(),
    val confirmed: Boolean = false,
    val diets: List<Diet> = emptyList(),
    val dietsConfirmed: Boolean = false,
)

/** What a caller sends; null keeps the stored value (older apps do not know the field). */
data class CategoryChange(
    val mealTypes: List<MealType>?,
    val mainIngredients: List<MainIngredient>?,
    val diets: List<Diet>?,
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

/** Without duplicates, in declaration order, with everything vegan implies. */
fun completedDiets(values: List<Diet>): List<Diet> {
    val implied = if (Diet.VEGAN in values) IMPLIED_BY_VEGAN else emptyList()
    return (values + implied).distinct().sorted()
}

/** Only sent groups are confirmed. Meat or fish from a caller that does not know diets discards them (ADR-0027). */
fun RecipeCategories.changedBy(change: CategoryChange): RecipeCategories {
    val newMealTypes = change.mealTypes?.let(::validatedMealTypes) ?: mealTypes
    val newIngredients = change.mainIngredients?.let(::validatedMainIngredients) ?: mainIngredients
    val sentDiets = change.diets?.let(::completedDiets)
    val newDiets = sentDiets ?: diets
    // Vegan always comes with vegetarian.
    val conflict = Diet.VEGETARIAN in newDiets && newIngredients.any { it in MEAT_OR_FISH }
    if (conflict && sentDiets != null) {
        throw AppException.Validation("„Vegetarisch“ und „vegan“ passen nicht zu Fleisch oder Fisch")
    }
    return RecipeCategories(
        mealTypes = newMealTypes,
        mainIngredients = newIngredients,
        confirmed = change.mealTypes != null || confirmed,
        diets = if (conflict) emptyList() else newDiets,
        dietsConfirmed = sentDiets != null || (dietsConfirmed && !conflict),
    )
}
