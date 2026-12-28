package de.familyplanner.android.feature.meals.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import de.familyplanner.android.core.ui.theme.FamilyPlannerTheme
import de.familyplanner.android.feature.meals.domain.plan.CourseType
import de.familyplanner.android.feature.meals.domain.plan.DishCourse
import de.familyplanner.android.feature.meals.domain.plan.EditorMode
import de.familyplanner.android.feature.meals.fakes.childBen
import de.familyplanner.android.feature.meals.fakes.childDish
import de.familyplanner.android.feature.meals.fakes.parentAnna
import de.familyplanner.android.feature.meals.fakes.thisWeek
import de.familyplanner.android.feature.meals.ui.dish.CourseEvent
import de.familyplanner.android.feature.meals.ui.dish.CourseForm
import de.familyplanner.android.feature.meals.ui.dish.DishEditEvent
import de.familyplanner.android.feature.meals.ui.dish.DishEditScreen
import de.familyplanner.android.feature.meals.ui.dish.DishEditUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class DishCourseScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val date = thisWeek.plusDays(1)
    private val events = mutableListOf<DishEditEvent>()
    private val picks = mutableListOf<CourseType?>()

    private fun state(courses: Map<CourseType, CourseForm> = emptyMap()) =
        DishEditUiState(
            dishId = null,
            weekStart = thisWeek,
            date = date,
            cookId = parentAnna.id,
            parents = listOf(parentAnna),
            allowedDates = setOf(date),
            isLoading = false,
            courses = courses,
        )

    private val dessert = mapOf(CourseType.DESSERT to CourseForm("Apfelringe", "4 Äpfel"))

    private fun show(state: DishEditUiState) =
        compose.setContent {
            FamilyPlannerTheme { DishEditScreen(state, { events += it }, { picks += it }, {}) }
        }

    private fun courseEvents() = events.filterIsInstance<DishEditEvent.Course>().map { it.event }

    @Test
    fun `REQ-MEAL-081 editor offers to add starter and dessert`() {
        show(state())

        compose.onNodeWithText("+ Vorspeise").performScrollTo().performClick()
        compose.onNodeWithText("+ Nachspeise").performScrollTo().performClick()

        assertEquals(listOf(CourseEvent.Add(CourseType.STARTER), CourseEvent.Add(CourseType.DESSERT)), courseEvents())
    }

    @Test
    fun `REQ-MEAL-081 open dessert section edits and removes the course`() {
        show(state(dessert))

        compose.onNodeWithText("+ Nachspeise").assertDoesNotExist()
        compose.onNodeWithText("Name der Nachspeise").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("4 Äpfel").performScrollTo().performTextInput("!")
        compose.onNodeWithText("Nachspeise entfernen").performScrollTo().performClick()

        assertEquals(CourseEvent.Remove(CourseType.DESSERT), courseEvents().last())
    }

    @Test
    fun `REQ-MEAL-084 recipe buttons name their part of the dish`() {
        show(state(dessert))

        compose.onNodeWithContentDescription("Rezept für Nachspeise wählen").performScrollTo().performClick()

        assertEquals(listOf<CourseType?>(CourseType.DESSERT), picks)
    }

    @Test
    fun `REQ-MEAL-082 review shows the dessert above the approval`() {
        val dish = childDish.copy(courses = listOf(DishCourse(CourseType.DESSERT, "Apfelringe")))
        show(
            state(dessert).copy(
                mode = EditorMode.PARENT_REVIEW,
                existing = dish,
                dishId = dish.id,
                cookId = childBen.id,
            ),
        )

        compose.onNodeWithText("Nachspeise: Apfelringe").assertIsDisplayed()
    }

    @Test
    fun `REQ-MEAL-081 moving shows the courses locked`() {
        show(state(dessert).copy(mode = EditorMode.PARENT_MOVE))

        compose.onNodeWithText("Apfelringe").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("+ Vorspeise").assertDoesNotExist()
        compose.onNodeWithText("Nachspeise entfernen").assertDoesNotExist()
        compose.onNodeWithContentDescription("Rezept für Nachspeise wählen").assertDoesNotExist()
    }
}
