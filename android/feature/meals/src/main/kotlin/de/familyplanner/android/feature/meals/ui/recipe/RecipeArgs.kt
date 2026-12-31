package de.familyplanner.android.feature.meals.ui.recipe

import de.familyplanner.android.feature.meals.domain.plan.CourseType
import de.familyplanner.android.feature.meals.domain.recipe.MealType
import java.time.LocalDate

/** Je ein Koin-Parameter (Koin unterscheidet Parameter nach Typ). [pick]: Rezept für den Gericht-Editor wählen. */
data class RecipeListArgs(
    val pick: Boolean = false,
    /** Vorauswahl beim Planen (REQ-MEAL-089). */
    val mealType: MealType? = null,
)

/** [dishDate]/[dishId]: Ansicht zu einem Gericht — Zutaten mit dessen Mengen (REQ-MEAL-063). */
data class RecipeViewArgs(
    val recipeId: String,
    val dishDate: LocalDate? = null,
    val dishId: String? = null,
    /** Mengen dieser Vor- oder Nachspeise statt der des Hauptgerichts (REQ-MEAL-084). */
    val course: CourseType? = null,
)

/** [recipeId] `null` = neues Rezept. [importText]: geteilter Text/Link, der Import startet sofort (nur neu, nur Eltern). */
data class RecipeEditArgs(
    val recipeId: String? = null,
    val importText: String? = null,
)
