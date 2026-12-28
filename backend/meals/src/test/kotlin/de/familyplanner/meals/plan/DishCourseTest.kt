package de.familyplanner.meals.plan

import de.familyplanner.core.error.AppException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DishCourseTest {
    private val starter = DishCourse(CourseType.STARTER, "Salat")
    private val dessert = DishCourse(CourseType.DESSERT, "Apfelringe")

    @Test
    fun `REQ-MEAL-081 courses are returned in serving order`() {
        assertEquals(listOf(starter, dessert), requireDistinctCourses(listOf(dessert, starter)))
    }

    @Test
    fun `REQ-MEAL-081 no courses are allowed`() {
        assertEquals(emptyList(), requireDistinctCourses(emptyList()))
    }

    @Test
    fun `REQ-MEAL-081 two desserts are rejected`() {
        assertFailsWith<AppException.Validation> { requireDistinctCourses(listOf(dessert, dessert.copy(name = "Eis"))) }
    }
}
