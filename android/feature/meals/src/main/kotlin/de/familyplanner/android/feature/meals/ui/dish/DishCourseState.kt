package de.familyplanner.android.feature.meals.ui.dish

import de.familyplanner.android.feature.meals.domain.plan.CourseInput
import de.familyplanner.android.feature.meals.domain.plan.CourseType
import de.familyplanner.android.feature.meals.domain.plan.DishCourse
import de.familyplanner.android.feature.meals.domain.plan.PlanLimits
import de.familyplanner.android.feature.meals.domain.recipe.Recipe
import de.familyplanner.android.feature.meals.domain.recipe.RecipeLimits
import de.familyplanner.android.feature.meals.domain.recipe.RecipeRef
import de.familyplanner.android.feature.meals.domain.recipe.defaultServings

/** Formularwerte einer Vor- oder Nachspeise (ADR-0025). */
data class CourseForm(
    val name: String = "",
    val ingredientsText: String = "",
    val recipeId: String? = null,
    val servings: Int? = null,
    /** Geladenes Rezept; nur damit lassen sich Portionen neu rechnen. */
    val recipe: Recipe? = null,
) {
    val recipeRef: RecipeRef? get() = recipeId?.let { id -> servings?.let { RecipeRef(id, it) } }
}

sealed interface CourseEvent {
    val type: CourseType

    data class Add(
        override val type: CourseType,
    ) : CourseEvent

    data class Remove(
        override val type: CourseType,
    ) : CourseEvent

    data class NameChanged(
        override val type: CourseType,
        val value: String,
    ) : CourseEvent

    data class IngredientsChanged(
        override val type: CourseType,
        val value: String,
    ) : CourseEvent

    data class ServingsChanged(
        override val type: CourseType,
        val value: Int,
    ) : CourseEvent

    data class ClearRecipe(
        override val type: CourseType,
    ) : CourseEvent
}

/**
 * Reine Zustandsänderung. Tippen und Hinzufügen gehen immer außer bei gesperrten Feldern (wie beim Hauptgericht);
 * Portionen, Rezeptbezug und Entfernen warten auf ein ladendes Rezept, sonst öffnete es den Abschnitt wieder.
 */
internal fun DishEditUiState.withCourseEvent(event: CourseEvent): DishEditUiState {
    val needsRecipeIdle =
        event is CourseEvent.ServingsChanged || event is CourseEvent.ClearRecipe || event is CourseEvent.Remove
    if (fieldsLocked || (needsRecipeIdle && !canUseRecipe)) return this
    return when (event) {
        is CourseEvent.Add -> if (event.type in courses) this else withCourse(event.type, CourseForm())
        is CourseEvent.Remove -> copy(courses = courses - event.type)
        is CourseEvent.NameChanged -> changed(event.type) { it.copy(name = event.value.take(PlanLimits.NAME_MAX)) }
        is CourseEvent.IngredientsChanged -> changed(event.type) { it.copy(ingredientsText = event.value) }
        is CourseEvent.ServingsChanged -> changed(event.type) { it.withServings(event.value) }
        is CourseEvent.ClearRecipe -> changed(event.type) { it.copy(recipeId = null, servings = null, recipe = null) }
    }
}

/** Wie [withPickedRecipe], aber für einen Gang; öffnet den Abschnitt bei Bedarf. */
internal fun DishEditUiState.withPickedCourseRecipe(
    type: CourseType,
    recipe: Recipe,
): DishEditUiState {
    val servings = defaultServings(presentByDate[date] ?: 0)
    val form =
        CourseForm(
            name = recipe.name.take(PlanLimits.NAME_MAX),
            ingredientsText = ingredientsFor(recipe, servings),
            recipeId = recipe.id,
            servings = servings,
            recipe = recipe,
        )
    return withCourse(type, form).copy(isRecipeLoading = false)
}

/** Rezept zum bestehenden Bezug eines Gangs, sofern der Gang inzwischen nicht geändert wurde. */
internal fun DishEditUiState.withLinkedCourseRecipe(
    type: CourseType,
    recipe: Recipe,
): DishEditUiState = changed(type) { if (it.recipeId == recipe.id && it.recipe == null) it.copy(recipe = recipe) else it }

internal fun List<DishCourse>.toForms(): Map<CourseType, CourseForm> =
    associate { it.type to CourseForm(it.name, it.ingredients.joinToString("\n"), it.recipeId, it.servings) }

/** In der Reihenfolge des Essens; auch bei gesperrten Feldern, damit Verschieben nichts entfernt. */
internal fun DishEditUiState.courseInputs(): List<CourseInput> =
    CourseType.entries.mapNotNull { type ->
        courses[type]?.let { CourseInput(type, it.name, it.ingredientsText, it.recipeRef) }
    }

private fun DishEditUiState.withCourse(
    type: CourseType,
    form: CourseForm,
): DishEditUiState = copy(courses = courses + (type to form))

private fun DishEditUiState.changed(
    type: CourseType,
    change: (CourseForm) -> CourseForm,
): DishEditUiState = courses[type]?.let { withCourse(type, change(it)) } ?: this

private fun CourseForm.withServings(value: Int): CourseForm {
    val current = recipe ?: return this
    val servings = value.coerceIn(RecipeLimits.SERVINGS_MIN, RecipeLimits.SERVINGS_MAX)
    return copy(servings = servings, ingredientsText = ingredientsFor(current, servings))
}
