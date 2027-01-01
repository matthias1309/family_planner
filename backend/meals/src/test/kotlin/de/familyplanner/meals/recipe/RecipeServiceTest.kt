package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException
import de.familyplanner.core.member.MemberId
import de.familyplanner.meals.fakes.PlanFixture
import de.familyplanner.meals.fakes.lines
import de.familyplanner.meals.plan.Ingredient
import kotlinx.coroutines.test.runTest
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecipeServiceTest {
    private val service = PlanFixture().recipes
    private val parent = MemberId("parent-1")

    private fun input(
        name: String = "Carbonara",
        ingredients: List<Ingredient> = lines("Nudeln", "Speck"),
    ) = RecipeInput(name, 4, ingredients, listOf("Kochen"), null)

    @Test
    fun `REQ-MEAL-060 parent creates recipe with validated content`() =
        runTest {
            // Act
            val recipe = service.create(parent, input(name = " Carbonara "))

            // Assert
            assertEquals("Carbonara", recipe.name)
            assertEquals(parent, recipe.createdBy)
            assertEquals(recipe, service.get(recipe.id))
        }

    @Test
    fun `REQ-MEAL-060 recipe needs at least one ingredient`() =
        runTest {
            assertFailsWith<AppException.Validation> { service.create(parent, input(ingredients = emptyList())) }
        }

    @Test
    fun `REQ-MEAL-060 duplicate name returns conflict`() =
        runTest {
            service.create(parent, input("Carbonara"))
            assertFailsWith<AppException.Conflict> { service.create(parent, input("CARBONARA")) }
        }

    @Test
    fun `REQ-MEAL-060 update keeps creator and allows same name`() =
        runTest {
            // Arrange
            val recipe = service.create(parent, input())

            // Act
            val updated = service.update(recipe.id, input(ingredients = lines("Nudeln")))

            // Assert
            assertEquals(parent, updated.createdBy)
            assertEquals(lines("Nudeln"), service.get(recipe.id).ingredients)
        }

    @Test
    fun `REQ-MEAL-060 update to name of another recipe returns conflict`() =
        runTest {
            service.create(parent, input("Carbonara"))
            val other = service.create(parent, input("Quesadilla"))
            assertFailsWith<AppException.Conflict> { service.update(other.id, input("carbonara")) }
        }

    @Test
    fun `REQ-MEAL-060 unknown recipe returns not found`() =
        runTest {
            val unknown = RecipeId("nope")
            assertFailsWith<AppException.NotFound> { service.get(unknown) }
            assertFailsWith<AppException.NotFound> { service.update(unknown, input()) }
            assertFailsWith<AppException.NotFound> { service.delete(unknown) }
        }

    private fun categorizedInput(
        mealTypes: List<MealType>? = null,
        mainIngredients: List<MainIngredient>? = null,
    ) = input().copy(mealTypes = mealTypes, mainIngredients = mainIngredients)

    @Test
    fun `REQ-MEAL-086 new recipe without categories is an unconfirmed main dish`() =
        runTest {
            val recipe = service.create(parent, input())

            assertEquals(RecipeCategories(listOf(MealType.MAIN), emptyList(), confirmed = false), recipe.categories)
        }

    @Test
    fun `REQ-MEAL-086 soup can be starter and main dish`() =
        runTest {
            val recipe = service.create(parent, categorizedInput(listOf(MealType.MAIN, MealType.STARTER)))

            assertEquals(listOf(MealType.STARTER, MealType.MAIN), recipe.categories.mealTypes)
            assertTrue(recipe.categories.confirmed)
        }

    @Test
    fun `REQ-MEAL-086 update without categories keeps them`() =
        runTest {
            // Arrange
            val input = categorizedInput(listOf(MealType.DESSERT), listOf(MainIngredient.DOUGH))
            val recipe = service.create(parent, input)

            // Act
            service.update(recipe.id, input())

            // Assert
            assertEquals(recipe.categories, service.get(recipe.id).categories)
        }

    @Test
    fun `REQ-MEAL-086 update without meal types does not confirm`() =
        runTest {
            val recipe = service.create(parent, input())

            val updated = service.update(recipe.id, categorizedInput(mainIngredients = listOf(MainIngredient.RICE)))

            assertEquals(listOf(MainIngredient.RICE), updated.categories.mainIngredients)
            assertFalse(updated.categories.confirmed)
        }

    @Test
    fun `REQ-MEAL-086 empty list clears main ingredients`() =
        runTest {
            val recipe = service.create(parent, categorizedInput(mainIngredients = listOf(MainIngredient.RICE)))

            val updated = service.update(recipe.id, categorizedInput(mainIngredients = emptyList()))

            assertEquals(emptyList(), updated.categories.mainIngredients)
        }

    @Test
    fun `REQ-MEAL-092 saving categories keeps ingredients and steps`() =
        runTest {
            // Arrange
            val recipe = service.create(parent, input())

            // Act
            service.saveCategories(recipe.id, listOf(MealType.DESSERT), listOf(MainIngredient.DOUGH))

            // Assert
            val saved = service.get(recipe.id)
            assertEquals(RecipeCategories(listOf(MealType.DESSERT), listOf(MainIngredient.DOUGH), confirmed = true), saved.categories)
            assertEquals(recipe, saved.copy(categories = recipe.categories))
        }

    @Test
    fun `REQ-MEAL-092 invalid categories are rejected before the recipe is looked up`() =
        runTest {
            assertFailsWith<AppException.Validation> { service.saveCategories(RecipeId("nope"), emptyList(), emptyList()) }
        }

    @Test
    fun `REQ-MEAL-092 unknown recipe is not found`() =
        runTest {
            assertFailsWith<AppException.NotFound> { service.saveCategories(RecipeId("nope"), listOf(MealType.MAIN), emptyList()) }
        }

    @Test
    fun `REQ-MEAL-093 create completes vegan and confirms`() =
        runTest {
            val recipe = service.create(parent, input().copy(diets = listOf(Diet.VEGAN)))

            assertEquals(listOf(Diet.VEGETARIAN, Diet.VEGAN, Diet.LACTOSE_FREE), recipe.categories.diets)
            assertTrue(recipe.categories.dietsConfirmed)
        }

    @Test
    fun `REQ-MEAL-093 update without diets keeps them`() =
        runTest {
            val recipe = service.create(parent, input().copy(diets = listOf(Diet.GLUTEN_FREE)))

            service.update(recipe.id, input())

            assertEquals(recipe.categories, service.get(recipe.id).categories)
        }

    @Test
    fun `REQ-MEAL-093 saving categories without diets keeps them`() =
        runTest {
            val recipe = service.create(parent, input().copy(diets = listOf(Diet.GLUTEN_FREE)))

            service.saveCategories(recipe.id, listOf(MealType.DESSERT), emptyList())

            val categories = service.get(recipe.id).categories
            assertEquals(listOf(Diet.GLUTEN_FREE), categories.diets)
            assertTrue(categories.dietsConfirmed)
        }

    @Test
    fun `REQ-MEAL-095 saving diets confirms them`() =
        runTest {
            val recipe = service.create(parent, input())

            service.saveCategories(recipe.id, listOf(MealType.MAIN), emptyList(), emptyList())

            assertTrue(service.get(recipe.id).categories.dietsConfirmed)
        }

    @Test
    fun `REQ-MEAL-093 contradicting diets are rejected before the recipe is looked up`() =
        runTest {
            assertFailsWith<AppException.Validation> {
                service.saveCategories(RecipeId("nope"), listOf(MealType.MAIN), listOf(MainIngredient.MEAT), listOf(Diet.VEGAN))
            }
        }

    @Test
    fun `REQ-MEAL-090 today is the day in Berlin`() =
        runTest {
            val fixture = PlanFixture(start = Instant.parse("2026-10-14T22:30:00Z"))

            fixture.recipes.list(null)

            assertEquals(LocalDate.parse("2026-10-15"), fixture.recipeRepository.requestedToday)
        }

    @Test
    fun `REQ-MEAL-060 deleted recipe is gone`() =
        runTest {
            val recipe = service.create(parent, input())
            service.delete(recipe.id)
            assertEquals(emptyList(), service.list(null))
        }
}
