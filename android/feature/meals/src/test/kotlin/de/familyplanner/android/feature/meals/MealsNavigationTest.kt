package de.familyplanner.android.feature.meals

import de.familyplanner.android.feature.meals.domain.plan.CourseType
import de.familyplanner.android.feature.meals.domain.recipe.MealType
import kotlin.test.Test
import kotlin.test.assertEquals

class MealsNavigationTest {
    @Test
    fun `REQ-MEAL-089 picking preselects the meal type of the course`() {
        assertEquals(MealType.MAIN, mealTypeFor(null))
        assertEquals(MealType.STARTER, mealTypeFor(CourseType.STARTER))
        assertEquals(MealType.DESSERT, mealTypeFor(CourseType.DESSERT))
    }
}
