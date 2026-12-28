package de.familyplanner.meals.plan

import de.familyplanner.core.error.AppException

/** Declared in serving order; stored by name. */
enum class CourseType { STARTER, DESSERT }

/** Starter or dessert of a dish (ADR-0025); cook, day and status belong to the dish. */
data class DishCourse(
    val type: CourseType,
    val name: String,
    val ingredients: List<Ingredient> = emptyList(),
    val recipe: RecipeRef? = null,
)

/** At most one course per type, returned in serving order. */
fun requireDistinctCourses(courses: List<DishCourse>): List<DishCourse> {
    if (courses.distinctBy { it.type }.size != courses.size) {
        throw AppException.Validation("Höchstens eine Vorspeise und eine Nachspeise")
    }
    return courses.sortedBy { it.type }
}
