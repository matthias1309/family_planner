package de.familyplanner.android.feature.meals.domain.recipe

import java.time.LocalDate

enum class RecipeSort { NAME, LONGEST_AGO }

/** Leere Gruppe = keine Einschränkung; innerhalb einer Gruppe ODER, zwischen den Gruppen UND (REQ-MEAL-088). */
data class RecipeFilter(
    val mealTypes: Set<MealType> = emptySet(),
    val mainIngredients: Set<MainIngredient> = emptySet(),
) {
    val isActive: Boolean get() = mealTypes.isNotEmpty() || mainIngredients.isNotEmpty()

    fun matches(categories: RecipeCategories): Boolean =
        (mealTypes.isEmpty() || categories.mealTypes.any { it in mealTypes }) &&
            (mainIngredients.isEmpty() || categories.mainIngredients.any { it in mainIngredients })
}

/** Name oder Zutat enthält [query] ohne Groß-/Kleinschreibung, Namenstreffer zuerst (wie der Server, REQ-MEAL-091). */
fun filterRecipes(
    recipes: List<RecipeSummary>,
    query: String,
): List<RecipeSummary> {
    val needle = query.trim()
    if (needle.isEmpty()) return recipes
    val (byName, others) = recipes.partition { it.name.contains(needle, ignoreCase = true) }
    return byName + others.filter { recipe -> recipe.ingredientNames.any { it.contains(needle, ignoreCase = true) } }
}

/** Noch nie gehabt zuerst, dann der älteste Tag; Gleichstand nach Name (REQ-MEAL-090). */
private val LongestAgoFirst: Comparator<RecipeSummary> =
    compareBy<RecipeSummary, LocalDate?>(nullsFirst()) { it.lastPlannedOn }.thenBy { it.name.lowercase() }

fun visibleRecipes(
    recipes: List<RecipeSummary>,
    query: String,
    filter: RecipeFilter,
    sort: RecipeSort,
): List<RecipeSummary> {
    val found = filterRecipes(recipes, query).filter { filter.matches(it.categories) }
    return when (sort) {
        RecipeSort.NAME -> found
        RecipeSort.LONGEST_AGO -> found.sortedWith(LongestAgoFirst)
    }
}
