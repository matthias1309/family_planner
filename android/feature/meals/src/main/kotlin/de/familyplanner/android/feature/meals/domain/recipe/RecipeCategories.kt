package de.familyplanner.android.feature.meals.domain.recipe

/** In der Reihenfolge des Essens (ADR-0026). */
enum class MealType(
    val label: String,
) {
    STARTER("Vorspeise"),
    MAIN("Hauptspeise"),
    DESSERT("Nachspeise"),
}

enum class MainIngredient(
    val label: String,
) {
    MEAT("Fleisch"),
    FISH("Fisch"),
    PASTA("Nudeln"),
    RICE("Reis"),
    POTATOES("Kartoffeln"),
    VEGETABLES("Gemüse"),
    LEGUMES("Hülsenfrüchte"),
    DOUGH("Teig/Brot"),
}

/** Feste Kategorien eines Rezepts; ohne Angabe gilt „Hauptspeise“ (REQ-MEAL-086). */
data class RecipeCategories(
    val mealTypes: Set<MealType> = setOf(MealType.MAIN),
    val mainIngredients: Set<MainIngredient> = emptySet(),
) {
    fun toggled(type: MealType) = copy(mealTypes = mealTypes.toggled(type))

    /** Eine dritte Hauptzutat wird ignoriert. */
    fun toggled(ingredient: MainIngredient): RecipeCategories {
        val changed = mainIngredients.toggled(ingredient)
        return if (changed.size > RecipeLimits.MAIN_INGREDIENTS_MAX) this else copy(mainIngredients = changed)
    }
}

internal fun <T> Set<T>.toggled(value: T): Set<T> = if (value in this) this - value else this + value
