package de.familyplanner.android.feature.meals.domain.plan

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.validationFailure
import de.familyplanner.android.feature.meals.domain.recipe.Ingredient
import de.familyplanner.android.feature.meals.domain.recipe.RecipeRef
import de.familyplanner.android.feature.meals.domain.recipe.ingredientsFromText

/** In der Reihenfolge des Essens. */
enum class CourseType(
    val label: String,
) {
    STARTER("Vorspeise"),
    DESSERT("Nachspeise"),
}

/** Vor- oder Nachspeise eines Gerichts (ADR-0025); [ingredients] sind Anzeigetexte wie bei [Dish]. */
data class DishCourse(
    val type: CourseType,
    val name: String,
    val ingredients: List<String> = emptyList(),
    val recipeId: String? = null,
    val servings: Int? = null,
    val recipeImageId: String? = null,
)

/** Formularwerte (roh, ungeprüft). */
data class CourseInput(
    val type: CourseType,
    val name: String,
    val ingredientsText: String,
    val recipe: RecipeRef? = null,
)

/** Bereinigte Eingabe. */
data class CourseDraft(
    val type: CourseType,
    val name: String,
    val ingredients: List<Ingredient>,
    val recipe: RecipeRef? = null,
)

/** Prüft wie das Hauptgericht; die Meldung nennt den Teil. Zutaten sind immer optional. */
internal fun validateCourses(courses: List<CourseInput>): ApiResult.Failure? =
    courses.firstNotNullOfOrNull { course ->
        val message = (validateDish(course.name, course.ingredientsText)?.error as? AppError.Validation)?.message
        message?.let { validationFailure("${course.type.label}: $it") }
    }

internal fun CourseInput.toDraft() = CourseDraft(type, name.trim(), ingredientsFromText(ingredientsText), recipe)
