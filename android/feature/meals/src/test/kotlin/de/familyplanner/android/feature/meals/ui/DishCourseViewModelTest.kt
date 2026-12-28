package de.familyplanner.android.feature.meals.ui

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.feature.meals.domain.cooking.ReviewDishUseCase
import de.familyplanner.android.feature.meals.domain.plan.CourseDraft
import de.familyplanner.android.feature.meals.domain.plan.CourseType
import de.familyplanner.android.feature.meals.domain.plan.DeleteDishUseCase
import de.familyplanner.android.feature.meals.domain.plan.Dish
import de.familyplanner.android.feature.meals.domain.plan.DishCourse
import de.familyplanner.android.feature.meals.domain.plan.DishUseCases
import de.familyplanner.android.feature.meals.domain.plan.EditorMode
import de.familyplanner.android.feature.meals.domain.plan.LoadDishEditorUseCase
import de.familyplanner.android.feature.meals.domain.plan.SaveDishUseCase
import de.familyplanner.android.feature.meals.domain.recipe.Ingredient
import de.familyplanner.android.feature.meals.domain.recipe.LoadRecipeUseCase
import de.familyplanner.android.feature.meals.domain.recipe.RecipeRef
import de.familyplanner.android.feature.meals.fakes.FakeAttendanceRepository
import de.familyplanner.android.feature.meals.fakes.FakeCookingRepository
import de.familyplanner.android.feature.meals.fakes.FakeMealPlanRepository
import de.familyplanner.android.feature.meals.fakes.FakeRecipeRepository
import de.familyplanner.android.feature.meals.fakes.FakeReminderSync
import de.familyplanner.android.feature.meals.fakes.childDish
import de.familyplanner.android.feature.meals.fakes.childSession
import de.familyplanner.android.feature.meals.fakes.parentSession
import de.familyplanner.android.feature.meals.fakes.planWeek
import de.familyplanner.android.feature.meals.fakes.weekPlanOf
import de.familyplanner.android.feature.meals.ui.dish.CourseEvent
import de.familyplanner.android.feature.meals.ui.dish.DishEditArgs
import de.familyplanner.android.feature.meals.ui.dish.DishEditEvent
import de.familyplanner.android.feature.meals.ui.dish.DishEditViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DishCourseViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val recipes = FakeRecipeRepository()
    private val plan = FakeMealPlanRepository()
    private val reminderSync = FakeReminderSync()
    private val attendance = FakeAttendanceRepository()
    private var sessions = InMemorySessionStore(parentSession)

    private val tuesday = planWeek.plusDays(1)
    private val dessert = DishCourse(CourseType.DESSERT, "Apfelringe", listOf("4 Äpfel"), "r-2", 4)
    private val soup = Dish("d-9", tuesday, "p-1", "Kartoffelsuppe", listOf("Kartoffeln"), courses = listOf(dessert))

    private fun viewModel(
        date: LocalDate = tuesday,
        dishId: String? = null,
    ) = DishEditViewModel(
        DishEditArgs(date, dishId),
        sessions,
        DishUseCases(
            LoadDishEditorUseCase(plan, attendance),
            SaveDishUseCase(plan, reminderSync),
            DeleteDishUseCase(plan, reminderSync),
            ReviewDishUseCase(FakeCookingRepository()),
            LoadRecipeUseCase(recipes),
        ),
    )

    private fun existing(dish: Dish): DishEditViewModel {
        plan.weekResult = { ApiResult.Success(weekPlanOf(it, dish)) }
        return viewModel(dish.date, dish.id)
    }

    private fun DishEditViewModel.course(event: CourseEvent) = onEvent(DishEditEvent.Course(event))

    private fun DishEditViewModel.dessert() = state.value.courses[CourseType.DESSERT]

    @Test
    fun `REQ-MEAL-081 added dessert is saved with the dish`() {
        plan.weekResult = { ApiResult.Success(weekPlanOf(it)) }
        val viewModel = viewModel()
        viewModel.onEvent(DishEditEvent.NameChanged("Kartoffelsuppe"))

        viewModel.course(CourseEvent.Add(CourseType.DESSERT))
        viewModel.course(CourseEvent.NameChanged(CourseType.DESSERT, "Apfelringe"))
        viewModel.course(CourseEvent.IngredientsChanged(CourseType.DESSERT, "4 Äpfel"))
        viewModel.onEvent(DishEditEvent.Save)

        assertEquals(
            listOf(CourseDraft(CourseType.DESSERT, "Apfelringe", listOf(Ingredient("Äpfel", 4.0)))),
            plan.created.single().courses,
        )
    }

    @Test
    fun `REQ-MEAL-081 courses are sent in meal order`() {
        plan.weekResult = { ApiResult.Success(weekPlanOf(it)) }
        val viewModel = viewModel()
        viewModel.onEvent(DishEditEvent.NameChanged("Suppe"))
        listOf(CourseType.DESSERT, CourseType.STARTER).forEach {
            viewModel.course(CourseEvent.Add(it))
            viewModel.course(CourseEvent.NameChanged(it, it.label))
        }

        viewModel.onEvent(DishEditEvent.Save)

        assertEquals(
            listOf(CourseType.STARTER, CourseType.DESSERT),
            plan.created
                .single()
                .courses
                .map { it.type },
        )
    }

    @Test
    fun `REQ-MEAL-081 existing courses are shown and saved unchanged`() {
        val viewModel = existing(soup)

        assertEquals("Apfelringe", viewModel.dessert()?.name)
        assertEquals("4 Äpfel", viewModel.dessert()?.ingredientsText)
        viewModel.onEvent(DishEditEvent.Save)

        assertEquals(
            RecipeRef("r-2", 4),
            plan.updated
                .single()
                .second.courses
                .single()
                .recipe,
        )
    }

    @Test
    fun `REQ-MEAL-081 removed dessert is saved as empty list`() {
        val viewModel = existing(soup)

        viewModel.course(CourseEvent.Remove(CourseType.DESSERT))
        viewModel.onEvent(DishEditEvent.Save)

        assertEquals(
            emptyList(),
            plan.updated
                .single()
                .second.courses,
        )
    }

    @Test
    fun `REQ-MEAL-081 blank course name blocks saving with message`() {
        plan.weekResult = { ApiResult.Success(weekPlanOf(it)) }
        val viewModel = viewModel()
        viewModel.onEvent(DishEditEvent.NameChanged("Suppe"))
        viewModel.course(CourseEvent.Add(CourseType.DESSERT))

        viewModel.onEvent(DishEditEvent.Save)

        assertEquals("Nachspeise: Bitte einen Namen eingeben.", (viewModel.state.value.error as? AppError.Validation)?.message)
        assertTrue(plan.created.isEmpty())
    }

    @Test
    fun `REQ-MEAL-081 child may add dessert without ingredients`() {
        sessions = InMemorySessionStore(childSession)
        plan.weekResult = { ApiResult.Success(weekPlanOf(it)) }
        val viewModel = viewModel()
        viewModel.onEvent(DishEditEvent.NameChanged("Curry"))
        viewModel.onEvent(DishEditEvent.IngredientsChanged("Reis"))
        viewModel.course(CourseEvent.Add(CourseType.DESSERT))
        viewModel.course(CourseEvent.NameChanged(CourseType.DESSERT, "Eis"))

        viewModel.onEvent(DishEditEvent.Save)

        assertEquals(
            "Eis",
            plan.created
                .single()
                .courses
                .single()
                .name,
        )
    }

    @Test
    fun `REQ-MEAL-081 moving an invalid day keeps the courses and locks them`() {
        val invalid = childDish.copy(dayValid = false, courses = listOf(dessert))
        val viewModel = existing(invalid)
        assertEquals(EditorMode.PARENT_MOVE, viewModel.state.value.mode)

        viewModel.course(CourseEvent.NameChanged(CourseType.DESSERT, "Anders"))
        viewModel.course(CourseEvent.Remove(CourseType.DESSERT))
        viewModel.course(CourseEvent.Add(CourseType.STARTER))
        viewModel.onEvent(DishEditEvent.DateSelected(planWeek.plusDays(3)))
        viewModel.onEvent(DishEditEvent.Save)

        val saved =
            plan.updated
                .single()
                .second.courses
                .single()
        assertEquals("Apfelringe", saved.name)
        assertEquals(RecipeRef("r-2", 4), saved.recipe)
    }

    @Test
    fun `REQ-MEAL-081 typing a course name while a recipe loads is kept`() {
        plan.weekResult = { ApiResult.Success(weekPlanOf(it)) }
        val viewModel = viewModel()
        viewModel.course(CourseEvent.Add(CourseType.STARTER))
        recipes.recipeGate = CompletableDeferred()
        viewModel.onEvent(DishEditEvent.RecipePicked("r-1"))

        viewModel.course(CourseEvent.NameChanged(CourseType.STARTER, "Salat"))
        viewModel.course(CourseEvent.Remove(CourseType.STARTER))

        assertEquals(
            "Salat",
            viewModel.state.value.courses[CourseType.STARTER]
                ?.name,
        )
    }

    @Test
    fun `REQ-MEAL-084 recipe for dessert leaves main dish untouched`() {
        plan.weekResult = { ApiResult.Success(weekPlanOf(it)) }
        val viewModel = viewModel()
        viewModel.onEvent(DishEditEvent.NameChanged("Suppe"))

        viewModel.onEvent(DishEditEvent.RecipePicked("r-2", CourseType.DESSERT))

        val form = viewModel.dessert()
        assertEquals("r-2", form?.recipeId)
        assertEquals("Spaghetti mit Lauch-Carbonara", form?.name)
        assertEquals(3, form?.servings)
        assertTrue(form?.ingredientsText.orEmpty().startsWith("375 g Vollkornspaghetti"))
        assertEquals("Suppe", viewModel.state.value.name)
        assertEquals("", viewModel.state.value.ingredientsText)
        assertNull(viewModel.state.value.recipeId)
    }

    @Test
    fun `REQ-MEAL-084 servings of dessert recalculate only the dessert`() {
        plan.weekResult = { ApiResult.Success(weekPlanOf(it)) }
        val viewModel = viewModel()
        viewModel.onEvent(DishEditEvent.RecipePicked("r-1"))
        viewModel.onEvent(DishEditEvent.RecipePicked("r-2", CourseType.DESSERT))
        val main = viewModel.state.value.ingredientsText

        viewModel.course(CourseEvent.ServingsChanged(CourseType.DESSERT, 8))

        assertEquals(8, viewModel.dessert()?.servings)
        assertTrue(
            viewModel
                .dessert()
                ?.ingredientsText
                .orEmpty()
                .startsWith("1000 g Vollkornspaghetti"),
        )
        assertEquals(main, viewModel.state.value.ingredientsText)
        assertEquals(3, viewModel.state.value.servings)
    }

    @Test
    fun `REQ-MEAL-084 clearing the recipe of the dessert keeps its texts`() {
        val viewModel = existing(soup)

        viewModel.course(CourseEvent.ClearRecipe(CourseType.DESSERT))

        assertNull(viewModel.dessert()?.recipeId)
        assertNull(viewModel.dessert()?.servings)
        assertEquals("4 Äpfel", viewModel.dessert()?.ingredientsText)
    }

    @Test
    fun `REQ-MEAL-084 linked recipe of an existing dessert is loaded for the servings`() {
        val viewModel = existing(soup)

        assertEquals("r-2", viewModel.dessert()?.recipe?.id)
    }

    @Test
    fun `REQ-MEAL-084 unloadable recipe of a course keeps the reference`() {
        recipes.recipeResult = { ApiResult.Failure(AppError.Network) }

        val viewModel = existing(soup)

        assertEquals("r-2", viewModel.dessert()?.recipeId)
        assertNull(viewModel.dessert()?.recipe)
    }

    @Test
    fun `REQ-MEAL-084 recipe picked before loading lands on the dessert`() {
        val gate = CompletableDeferred<Unit>()
        plan.weekGates[planWeek] = gate
        plan.weekResult = { ApiResult.Success(weekPlanOf(it)) }
        val viewModel = viewModel()

        viewModel.onEvent(DishEditEvent.RecipePicked("r-2", CourseType.DESSERT))
        gate.complete(Unit)

        assertEquals("r-2", viewModel.dessert()?.recipeId)
        assertNull(viewModel.state.value.recipeId)
    }
}
