package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException
import de.familyplanner.meals.recipe.Diet.GLUTEN_FREE
import de.familyplanner.meals.recipe.Diet.LACTOSE_FREE
import de.familyplanner.meals.recipe.Diet.VEGAN
import de.familyplanner.meals.recipe.Diet.VEGETARIAN
import de.familyplanner.meals.recipe.MainIngredient.FISH
import de.familyplanner.meals.recipe.MainIngredient.MEAT
import de.familyplanner.meals.recipe.MainIngredient.PASTA
import de.familyplanner.meals.recipe.MealType.DESSERT
import de.familyplanner.meals.recipe.MealType.MAIN
import de.familyplanner.meals.recipe.MealType.STARTER
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RecipeCategoriesTest {
    @Test
    fun `REQ-MEAL-086 meal types are distinct and in serving order`() {
        assertEquals(listOf(STARTER, MAIN, DESSERT), validatedMealTypes(listOf(DESSERT, MAIN, STARTER, MAIN)))
    }

    @Test
    fun `REQ-MEAL-086 empty meal types are rejected`() {
        assertFailsWith<AppException.Validation> { validatedMealTypes(emptyList()) }
    }

    @Test
    fun `REQ-MEAL-086 three main ingredients are rejected, duplicates are not`() {
        assertFailsWith<AppException.Validation> { validatedMainIngredients(listOf(MEAT, FISH, PASTA)) }
        assertEquals(listOf(PASTA), validatedMainIngredients(listOf(PASTA, PASTA, PASTA)))
        assertEquals(listOf(MEAT, PASTA), validatedMainIngredients(listOf(PASTA, MEAT)))
        assertEquals(emptyList(), validatedMainIngredients(emptyList()))
    }

    private fun change(
        diets: List<Diet>? = null,
        mainIngredients: List<MainIngredient>? = null,
        mealTypes: List<MealType>? = null,
    ) = CategoryChange(mealTypes, mainIngredients, diets)

    private val veganRecipe =
        RecipeCategories(confirmed = true, diets = listOf(VEGETARIAN, VEGAN, LACTOSE_FREE), dietsConfirmed = true)

    @Test
    fun `REQ-MEAL-093 vegan implies vegetarian and lactose free`() {
        assertEquals(listOf(VEGETARIAN, VEGAN, LACTOSE_FREE), completedDiets(listOf(VEGAN)))
    }

    @Test
    fun `REQ-MEAL-093 duplicates are removed and sorted`() {
        assertEquals(listOf(VEGETARIAN, GLUTEN_FREE), completedDiets(listOf(GLUTEN_FREE, VEGETARIAN, GLUTEN_FREE)))
    }

    @Test
    fun `REQ-MEAL-093 vegetarian or vegan with meat or fish is rejected`() {
        for (diet in listOf(VEGETARIAN, VEGAN)) {
            for (ingredient in listOf(MEAT, FISH)) {
                assertFailsWith<AppException.Validation> {
                    RecipeCategories().changedBy(change(listOf(diet), listOf(ingredient)))
                }
            }
        }
    }

    @Test
    fun `REQ-MEAL-093 meat can be lactose and gluten free`() {
        val changed = RecipeCategories().changedBy(change(listOf(LACTOSE_FREE, GLUTEN_FREE), listOf(MEAT)))

        assertEquals(listOf(LACTOSE_FREE, GLUTEN_FREE), changed.diets)
        assertEquals(true, changed.dietsConfirmed)
    }

    @Test
    fun `REQ-MEAL-093 sent diets are checked against the stored main ingredient`() {
        val stored = RecipeCategories(mainIngredients = listOf(MEAT))

        assertFailsWith<AppException.Validation> { stored.changedBy(change(listOf(VEGETARIAN))) }
    }

    @Test
    fun `REQ-MEAL-093 missing diets are kept and not confirmed`() {
        val unconfirmed = RecipeCategories(diets = listOf(GLUTEN_FREE))

        assertEquals(veganRecipe, veganRecipe.changedBy(change()))
        assertEquals(unconfirmed, unconfirmed.changedBy(change()))
    }

    @Test
    fun `REQ-MEAL-093 empty diets clear and confirm`() {
        val changed = RecipeCategories(diets = listOf(GLUTEN_FREE)).changedBy(change(diets = emptyList()))

        assertEquals(emptyList(), changed.diets)
        assertEquals(true, changed.dietsConfirmed)
    }

    @Test
    fun `REQ-MEAL-093 older app choosing meat discards diets and confirmation`() {
        val changed = veganRecipe.changedBy(change(mainIngredients = listOf(MEAT)))

        assertEquals(emptyList(), changed.diets)
        assertEquals(false, changed.dietsConfirmed)
        assertEquals(true, changed.confirmed)
    }

    @Test
    fun `REQ-MEAL-093 older app choosing meat keeps gluten free without vegetarian`() {
        val stored = RecipeCategories(diets = listOf(GLUTEN_FREE), dietsConfirmed = true)

        val changed = stored.changedBy(change(mainIngredients = listOf(MEAT)))

        assertEquals(listOf(GLUTEN_FREE), changed.diets)
        assertEquals(true, changed.dietsConfirmed)
    }

    @Test
    fun `REQ-MEAL-095 confirming categories alone leaves the diets open`() {
        val changed = RecipeCategories().changedBy(change(mealTypes = listOf(DESSERT), mainIngredients = emptyList()))

        assertEquals(true, changed.confirmed)
        assertEquals(false, changed.dietsConfirmed)
    }
}
