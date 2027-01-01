package de.familyplanner.meals.plan

import de.familyplanner.core.error.AppException
import de.familyplanner.core.member.Actor
import de.familyplanner.meals.fakes.PlanFixture
import de.familyplanner.meals.fakes.lines
import de.familyplanner.meals.recipe.RecipeId
import de.familyplanner.meals.recipe.RecipeInput
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DishCourseServiceTest {
    private val fixture = PlanFixture()
    private val service = fixture.mealPlan
    private val review = DishReviewService(fixture.planRepository, fixture.clock)
    private val date = LocalDate.parse("2026-10-20")

    private val starter = DishCourse(CourseType.STARTER, "Salat", lines("Gurke"))
    private val dessert = DishCourse(CourseType.DESSERT, "Apfelringe", lines("Apfel", "Zimt"))

    private fun input(
        cook: Actor,
        courses: List<DishCourse>?,
        ingredients: List<Ingredient> = lines("Kartoffeln"),
        recipe: RecipeRef? = null,
    ) = DishInput(date, cook.id, "Kartoffelsuppe", ingredients, recipe, courses)

    private suspend fun stored(id: DishId) = checkNotNull(fixture.planRepository.findById(id))

    private suspend fun recipeId(actor: Actor): RecipeId =
        fixture.recipes.create(actor.id, RecipeInput("Pudding", 4, lines("Milch"), emptyList(), null)).id

    @Test
    fun `REQ-MEAL-081 parent saves dish with starter and dessert`() =
        runTest {
            val parent = fixture.parent()

            val dish = service.create(parent, input(parent, listOf(dessert, starter)))

            assertEquals(listOf(starter, dessert), dish.courses)
            assertEquals(dish, stored(dish.id))
        }

    @Test
    fun `REQ-MEAL-081 dish created without courses has none`() =
        runTest {
            val parent = fixture.parent()

            val dish = service.create(parent, input(parent, null))

            assertEquals(emptyList(), dish.courses)
        }

    @Test
    fun `REQ-MEAL-081 course name and ingredients are trimmed`() =
        runTest {
            val parent = fixture.parent()
            val untidy = DishCourse(CourseType.DESSERT, "  Eis ", listOf(Ingredient(" Vanille ")))

            val dish = service.create(parent, input(parent, listOf(untidy)))

            assertEquals(listOf(DishCourse(CourseType.DESSERT, "Eis", lines("Vanille"))), dish.courses)
        }

    @Test
    fun `REQ-MEAL-081 two desserts are rejected`() =
        runTest {
            val parent = fixture.parent()

            assertFailsWith<AppException.Validation> {
                service.create(parent, input(parent, listOf(dessert, dessert)))
            }
        }

    @Test
    fun `REQ-MEAL-081 blank course name is rejected`() =
        runTest {
            val parent = fixture.parent()

            assertFailsWith<AppException.Validation> {
                service.create(parent, input(parent, listOf(dessert.copy(name = " "))))
            }
        }

    @Test
    fun `REQ-MEAL-081 course name and ingredient limits`() =
        runTest {
            val parent = fixture.parent()
            val atLimit = dessert.copy(name = "x".repeat(60), ingredients = (1..30).map { Ingredient("Zutat $it") })

            val dish = service.create(parent, input(parent, listOf(atLimit)))

            assertEquals(listOf(atLimit), dish.courses)
            listOf(
                atLimit.copy(name = "x".repeat(61)),
                atLimit.copy(ingredients = (1..31).map { Ingredient("Zutat $it") }),
            ).forEach { tooLong ->
                assertFailsWith<AppException.Validation> {
                    service.update(parent, dish.id, input(parent, listOf(tooLong)))
                }
            }
        }

    @Test
    fun `REQ-MEAL-081 update without courses keeps them`() =
        runTest {
            val parent = fixture.parent()
            val dish = service.create(parent, input(parent, listOf(starter, dessert)))

            val updated = service.update(parent, dish.id, input(parent, null, lines("Lauch")))

            assertEquals(listOf(starter, dessert), updated.courses)
            assertEquals(lines("Lauch"), updated.ingredients)
            assertEquals(updated, stored(dish.id))
        }

    @Test
    fun `REQ-MEAL-081 update with empty list removes them`() =
        runTest {
            val parent = fixture.parent()
            val dish = service.create(parent, input(parent, listOf(starter, dessert)))

            val updated = service.update(parent, dish.id, input(parent, emptyList()))

            assertEquals(dish.copy(courses = emptyList()), updated)
        }

    @Test
    fun `REQ-MEAL-081 child may add dessert without ingredients`() =
        runTest {
            val child = fixture.child()
            val bare = DishCourse(CourseType.DESSERT, "Eis")

            val dish = service.create(child, input(child, listOf(bare)))

            assertEquals(DishStatus.SUBMITTED, dish.status)
            assertEquals(listOf(bare), dish.courses)
        }

    @Test
    fun `REQ-MEAL-081 child dish still needs an ingredient of its own`() =
        runTest {
            val child = fixture.child()

            assertFailsWith<AppException.Validation> {
                service.create(child, input(child, listOf(dessert), ingredients = emptyList()))
            }
        }

    @Test
    fun `REQ-MEAL-081 child may not add a course to another cook's dish`() =
        runTest {
            val parent = fixture.parent()
            val child = fixture.child()
            val dish = service.create(parent, input(parent, null))

            assertFailsWith<AppException.Forbidden> {
                service.update(child, dish.id, input(child, listOf(dessert)))
            }
        }

    @Test
    fun `REQ-MEAL-082 child change of dessert resubmits approved dish`() =
        runTest {
            val child = fixture.child()
            val dish = service.create(child, input(child, listOf(dessert)))
            review.approve(dish.id)

            val updated = service.update(child, dish.id, input(child, listOf(dessert.copy(name = "Eis"))))

            assertEquals(DishStatus.SUBMITTED, updated.status)
            assertEquals("Eis", updated.courses.single().name)
        }

    @Test
    fun `REQ-MEAL-084 course keeps recipe reference with servings`() =
        runTest {
            val parent = fixture.parent()
            val ref = RecipeRef(recipeId(parent), 3)

            val dish = service.create(parent, input(parent, listOf(dessert.copy(recipe = ref))))

            assertEquals(ref, dish.courses.single().recipe)
            assertNull(dish.recipe)
        }

    @Test
    fun `REQ-MEAL-084 unknown course recipe is not found`() =
        runTest {
            val parent = fixture.parent()
            val unknown = RecipeRef(RecipeId("missing"), 2)

            assertFailsWith<AppException.NotFound> {
                service.create(parent, input(parent, listOf(dessert.copy(recipe = unknown))))
            }
        }

    @Test
    fun `REQ-MEAL-084 bad course servings fail before an unknown dish recipe`() =
        runTest {
            val parent = fixture.parent()
            val badCourse = dessert.copy(recipe = RecipeRef(recipeId(parent), 99))
            val unknown = RecipeRef(RecipeId("missing"), 2)

            assertFailsWith<AppException.Validation> {
                service.create(parent, input(parent, listOf(badCourse), recipe = unknown))
            }
        }
}
