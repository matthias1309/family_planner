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

/** Ein fehlender Wert heißt „nicht geprüft“, nie „enthält“ (ADR-0027). */
enum class Diet(
    val label: String,
) {
    VEGETARIAN("Vegetarisch"),
    VEGAN("Vegan"),
    LACTOSE_FREE("Laktosefrei"),
    GLUTEN_FREE("Glutenfrei"),
}

private val ImpliedByVegan = setOf(Diet.VEGETARIAN, Diet.LACTOSE_FREE)
private val VeganGroup = ImpliedByVegan + Diet.VEGAN
private val Meatless = setOf(Diet.VEGETARIAN, Diet.VEGAN)
private val MeatOrFish = setOf(MainIngredient.MEAT, MainIngredient.FISH)

/** Feste Kategorien eines Rezepts; ohne Angabe gilt „Hauptspeise“ (REQ-MEAL-086). */
data class RecipeCategories(
    val mealTypes: Set<MealType> = setOf(MealType.MAIN),
    val mainIngredients: Set<MainIngredient> = emptySet(),
    val diets: Set<Diet> = emptySet(),
) {
    private val hasMeatOrFish: Boolean get() = mainIngredients.any { it in MeatOrFish }

    /** Nicht umschaltbar: durch „Vegan“ gesetzt oder durch Fleisch/Fisch ausgeschlossen (REQ-MEAL-093). */
    val lockedDiets: Set<Diet>
        get() =
            when {
                hasMeatOrFish -> Meatless
                Diet.VEGAN in diets -> ImpliedByVegan
                else -> emptySet()
            }

    fun toggled(type: MealType) = copy(mealTypes = mealTypes.toggled(type))

    /** Eine dritte Hauptzutat wird ignoriert. */
    fun toggled(ingredient: MainIngredient): RecipeCategories {
        val changed = mainIngredients.toggled(ingredient)
        return if (changed.size > RecipeLimits.MAIN_INGREDIENTS_MAX) this else withMainIngredients(changed)
    }

    /** „Vegan“ nimmt beim Abwählen mit, was es gesetzt hat: Sonst bliebe ein ungeprüftes „Laktosefrei“ stehen. */
    fun toggled(diet: Diet): RecipeCategories =
        when {
            diet in lockedDiets -> this
            diet != Diet.VEGAN -> copy(diets = diets.toggled(diet))
            Diet.VEGAN in diets -> copy(diets = diets - VeganGroup)
            else -> copy(diets = diets + VeganGroup)
        }

    /** Einziger Weg, Hauptzutaten zu setzen: Fleisch oder Fisch entfernt „Vegetarisch“ und „Vegan“. */
    fun withMainIngredients(ingredients: Set<MainIngredient>): RecipeCategories {
        val changed = copy(mainIngredients = ingredients)
        if (!changed.hasMeatOrFish) return changed
        return changed.copy(diets = diets - if (Diet.VEGAN in diets) VeganGroup else Meatless)
    }
}

internal fun <T> Set<T>.toggled(value: T): Set<T> = if (value in this) this - value else this + value
