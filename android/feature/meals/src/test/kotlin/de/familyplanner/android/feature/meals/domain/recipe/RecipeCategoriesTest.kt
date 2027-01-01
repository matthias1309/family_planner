package de.familyplanner.android.feature.meals.domain.recipe

import kotlin.test.Test
import kotlin.test.assertEquals

class RecipeCategoriesTest {
    private val none = RecipeCategories()
    private val vegan = none.toggled(Diet.VEGAN)

    @Test
    fun `REQ-MEAL-093 vegan sets and locks vegetarian and lactose free`() {
        assertEquals(setOf(Diet.VEGAN, Diet.VEGETARIAN, Diet.LACTOSE_FREE), vegan.diets)
        assertEquals(setOf(Diet.VEGETARIAN, Diet.LACTOSE_FREE), vegan.lockedDiets)
    }

    @Test
    fun `REQ-MEAL-093 removing vegan removes what it set`() {
        assertEquals(emptySet(), vegan.toggled(Diet.VEGAN).diets)
    }

    @Test
    fun `REQ-MEAL-093 gluten free survives removing vegan`() {
        val changed = none.toggled(Diet.GLUTEN_FREE).toggled(Diet.VEGAN).toggled(Diet.VEGAN)

        assertEquals(setOf(Diet.GLUTEN_FREE), changed.diets)
    }

    @Test
    fun `REQ-MEAL-093 a locked diet is ignored`() {
        assertEquals(vegan, vegan.toggled(Diet.VEGETARIAN))
        assertEquals(vegan, vegan.toggled(Diet.LACTOSE_FREE))
    }

    @Test
    fun `REQ-MEAL-093 meat or fish removes and locks vegetarian and vegan`() {
        listOf(MainIngredient.MEAT, MainIngredient.FISH).forEach { ingredient ->
            val changed = vegan.toggled(Diet.GLUTEN_FREE).toggled(ingredient)

            assertEquals(setOf(Diet.GLUTEN_FREE), changed.diets)
            assertEquals(setOf(Diet.VEGETARIAN, Diet.VEGAN), changed.lockedDiets)
            assertEquals(changed, changed.toggled(Diet.VEGAN))
        }
    }

    @Test
    fun `REQ-MEAL-093 meat keeps lactose free without vegan`() {
        val changed = none.toggled(Diet.LACTOSE_FREE).toggled(Diet.VEGETARIAN).toggled(MainIngredient.MEAT)

        assertEquals(setOf(Diet.LACTOSE_FREE), changed.diets)
    }

    @Test
    fun `REQ-MEAL-093 an ignored third main ingredient keeps the diets`() {
        val full = vegan.toggled(MainIngredient.PASTA).toggled(MainIngredient.RICE)

        assertEquals(full, full.toggled(MainIngredient.MEAT))
    }

    @Test
    fun `REQ-MEAL-093 removing meat unlocks but restores nothing`() {
        val changed = vegan.toggled(MainIngredient.MEAT).toggled(MainIngredient.MEAT)

        assertEquals(emptySet(), changed.diets)
        assertEquals(emptySet(), changed.lockedDiets)
    }
}
