package de.familyplanner.android.feature.meals.data.plan

import de.familyplanner.android.feature.meals.data.mapAllOrNull
import de.familyplanner.android.feature.meals.data.parseDate
import de.familyplanner.android.feature.meals.data.parseInstant
import de.familyplanner.android.feature.meals.data.recipe.toApi
import de.familyplanner.android.feature.meals.data.recipe.toDomain
import de.familyplanner.android.feature.meals.domain.plan.CourseDraft
import de.familyplanner.android.feature.meals.domain.plan.CourseType
import de.familyplanner.android.feature.meals.domain.plan.Dish
import de.familyplanner.android.feature.meals.domain.plan.DishCourse
import de.familyplanner.android.feature.meals.domain.plan.DishDraft
import de.familyplanner.android.feature.meals.domain.plan.DishStatus
import de.familyplanner.android.feature.meals.domain.plan.PlanDay
import de.familyplanner.android.feature.meals.domain.plan.WeekPlan
import de.familyplanner.android.feature.meals.domain.recipe.displayText
import de.familyplanner.api.model.DishCourseType
import de.familyplanner.api.model.SaveDishCourse
import de.familyplanner.api.model.SaveDishRequest
import de.familyplanner.api.model.Dish as ApiDish
import de.familyplanner.api.model.DishCourse as ApiDishCourse
import de.familyplanner.api.model.DishStatus as ApiDishStatus
import de.familyplanner.api.model.PlanDay as ApiPlanDay
import de.familyplanner.api.model.WeekPlan as ApiWeekPlan

private const val DAYS_PER_WEEK = 7

/** `null` bei einem unbekannten Status (Serverfehler statt Absturz). */
internal fun ApiDishStatus.toDomain(): DishStatus? = DishStatus.entries.firstOrNull { it.name == name }

internal fun ApiDish.toDomain(): Dish? {
    val day = parseDate(date) ?: return null
    val mappedStatus = status.toDomain()
    val mappedCourses = courses.orEmpty().mapAllOrNull { it.toDomain() }
    if (mappedStatus == null || mappedCourses == null) return null
    val cooked = cookedAt?.let { parseInstant(it) ?: return null }
    return Dish(
        id,
        day,
        cookId,
        name,
        ingredients,
        mappedStatus,
        rejectionReason,
        late,
        dayValid,
        recipeId,
        servings,
        cookedAt = cooked,
        recipeImageId = recipeImageId,
        courses = mappedCourses.sortedBy { it.type },
    )
}

/** `null` bei einem unbekannten Gang (wie beim Status). */
private fun ApiDishCourse.toDomain(): DishCourse? {
    val mappedType = CourseType.entries.firstOrNull { it.name == type.name } ?: return null
    val texts = ingredients.map { it.toDomain().displayText() }
    return DishCourse(mappedType, name, texts, recipeId, servings, recipeImageId)
}

private fun CourseDraft.toApi() =
    SaveDishCourse(
        type = DishCourseType.valueOf(type.name),
        name = name,
        ingredients = ingredients.map { it.toApi() },
        recipeId = recipe?.recipeId,
        servings = recipe?.servings,
    )

internal fun ApiPlanDay.toDomain(): PlanDay? {
    val day = parseDate(date) ?: return null
    val mapped = dish?.let { it.toDomain() ?: return null }
    return PlanDay(day, mapped)
}

/** Weniger oder mehr als sieben Tage sind ein Serverfehler, keine halbe Woche. */
internal fun ApiWeekPlan.toDomain(): WeekPlan? {
    val start = parseDate(weekStart) ?: return null
    val mapped = days.mapAllOrNull { it.toDomain() } ?: return null
    return if (mapped.size == DAYS_PER_WEEK) WeekPlan(start, mapped) else null
}

/** Ab 5b immer strukturiert; `ingredients` muss dann leer sein (Server: sonst 400). */
internal fun DishDraft.toApi() =
    SaveDishRequest(
        date = date.toString(),
        cookId = cookId,
        name = name,
        ingredients = emptyList(),
        structuredIngredients = ingredients.map { it.toApi() },
        recipeId = recipe?.recipeId,
        servings = recipe?.servings,
        // Immer eine Liste: `null` hieße für den Server „Gänge behalten“, sie ließen sich dann nicht entfernen.
        courses = courses.map { it.toApi() },
    )
