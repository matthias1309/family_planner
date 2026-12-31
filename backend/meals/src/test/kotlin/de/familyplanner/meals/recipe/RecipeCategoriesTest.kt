package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException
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
}
