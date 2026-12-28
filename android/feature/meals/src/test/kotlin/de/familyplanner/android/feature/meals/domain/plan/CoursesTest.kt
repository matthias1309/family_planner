package de.familyplanner.android.feature.meals.domain.plan

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.feature.meals.domain.recipe.Ingredient
import de.familyplanner.android.feature.meals.domain.recipe.RecipeRef
import de.familyplanner.android.feature.meals.fakes.FakeMealPlanRepository
import de.familyplanner.android.feature.meals.fakes.FakeReminderSync
import de.familyplanner.android.feature.meals.fakes.thisWeek
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CoursesTest {
    private val repository = FakeMealPlanRepository()
    private val save = SaveDishUseCase(repository, FakeReminderSync())

    private fun input(vararg courses: CourseInput) = DishInput(thisWeek, "p-1", "Kartoffelsuppe", "Kartoffeln", courses = courses.toList())

    private fun message(result: ApiResult<Dish>) = assertIs<AppError.Validation>(assertIs<ApiResult.Failure>(result).error).message

    @Test
    fun `REQ-MEAL-081 courses are trimmed and parsed`() =
        runTest {
            save(null, input(CourseInput(CourseType.DESSERT, " Apfelringe ", "4 Äpfel\n\n", RecipeRef("r-2", 3))))

            assertEquals(
                listOf(CourseDraft(CourseType.DESSERT, "Apfelringe", listOf(Ingredient("Äpfel", 4.0)), RecipeRef("r-2", 3))),
                repository.created.single().courses,
            )
        }

    @Test
    fun `REQ-MEAL-081 course ingredients stay optional when the main dish requires them`() =
        runTest {
            val result = save(null, input(CourseInput(CourseType.STARTER, "Salat", "")), ingredientsRequired = true)

            assertIs<ApiResult.Success<Dish>>(result)
        }

    @Test
    fun `REQ-MEAL-081 blank course name is rejected with the course in the message`() =
        runTest {
            val result = save(null, input(CourseInput(CourseType.DESSERT, "  ", "")))

            assertEquals("Nachspeise: Bitte einen Namen eingeben.", message(result))
            assertTrue(repository.created.isEmpty())
        }

    @Test
    fun `REQ-MEAL-081 too long course name and too many ingredients are rejected`() =
        runTest {
            val long = save(null, input(CourseInput(CourseType.STARTER, "x".repeat(PlanLimits.NAME_MAX + 1), "")))
            val lines = (1..PlanLimits.INGREDIENTS_MAX_COUNT + 1).joinToString("\n") { "Zutat $it" }
            val many = save(null, input(CourseInput(CourseType.STARTER, "Salat", lines)))

            assertTrue(message(long).startsWith("Vorspeise: "))
            assertTrue(message(many).startsWith("Vorspeise: "))
            assertTrue(repository.created.isEmpty())
        }
}
