package de.familyplanner.android.feature.meals.domain.recipe

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecipeFilterTest {
    private fun recipe(
        name: String,
        mealTypes: Set<MealType> = setOf(MealType.MAIN),
        mainIngredients: Set<MainIngredient> = emptySet(),
        ingredients: List<String> = emptyList(),
        lastPlannedOn: LocalDate? = null,
    ) = RecipeSummary(
        id = name,
        name = name,
        servings = 4,
        categories = RecipeCategories(mealTypes, mainIngredients),
        ingredientNames = ingredients,
        lastPlannedOn = lastPlannedOn,
    )

    private val pasta = recipe("Carbonara", mainIngredients = setOf(MainIngredient.PASTA), ingredients = listOf("Lauch"))
    private val risotto = recipe("Lauch-Risotto", mainIngredients = setOf(MainIngredient.RICE))
    private val crumble = recipe("Apfel-Crumble", mealTypes = setOf(MealType.DESSERT), ingredients = listOf("Apfel"))
    private val pudding = recipe("Pudding", mealTypes = setOf(MealType.DESSERT))
    private val all = listOf(pasta, risotto, crumble, pudding)

    private fun names(
        query: String = "",
        filter: RecipeFilter = RecipeFilter(),
        sort: RecipeSort = RecipeSort.NAME,
        recipes: List<RecipeSummary> = all,
    ) = visibleRecipes(recipes, query, filter, sort).map { it.name }

    @Test
    fun `REQ-MEAL-088 meal type and main ingredient are combined`() {
        val filter = RecipeFilter(setOf(MealType.MAIN), setOf(MainIngredient.PASTA))

        assertEquals(listOf("Carbonara"), names(filter = filter))
    }

    @Test
    fun `REQ-MEAL-088 two main ingredients match either`() {
        val filter = RecipeFilter(mainIngredients = setOf(MainIngredient.PASTA, MainIngredient.RICE))

        assertEquals(listOf("Carbonara", "Lauch-Risotto"), names(filter = filter))
    }

    @Test
    fun `REQ-MEAL-088 filter and query apply together`() {
        assertEquals(listOf("Apfel-Crumble"), names(query = "apfel", filter = RecipeFilter(setOf(MealType.DESSERT))))
    }

    @Test
    fun `REQ-MEAL-088 recipe without main ingredient is hidden by that filter`() {
        val filter = RecipeFilter(mainIngredients = setOf(MainIngredient.MEAT))

        assertTrue(names(filter = filter).isEmpty())
    }

    @Test
    fun `REQ-MEAL-088 filter is active only with a selection`() {
        assertFalse(RecipeFilter().isActive)
        assertTrue(RecipeFilter(setOf(MealType.MAIN)).isActive)
        assertTrue(RecipeFilter(mainIngredients = setOf(MainIngredient.FISH)).isActive)
    }

    @Test
    fun `REQ-MEAL-090 never planned first, then oldest, ties by name`() {
        val recipes =
            listOf(
                recipe("Neu gehabt", lastPlannedOn = LocalDate.parse("2026-12-30")),
                recipe("zimt nie"),
                recipe("Lange her", lastPlannedOn = LocalDate.parse("2026-10-01")),
                recipe("Apfel nie"),
                recipe("Auch lange her", lastPlannedOn = LocalDate.parse("2026-10-01")),
            )

        assertEquals(
            listOf("Apfel nie", "zimt nie", "Auch lange her", "Lange her", "Neu gehabt"),
            names(sort = RecipeSort.LONGEST_AGO, recipes = recipes),
        )
    }

    @Test
    fun `REQ-MEAL-090 name sort keeps the order of the list`() {
        assertEquals(all.map { it.name }, names())
    }

    @Test
    fun `REQ-MEAL-091 ingredient hit is found after name hits`() {
        assertEquals(listOf("Lauch-Risotto", "Carbonara"), names(query = " LAUCH "))
    }

    private fun diet(
        name: String,
        vararg diets: Diet,
    ) = recipe(name).copy(categories = RecipeCategories(diets = diets.toSet()))

    @Test
    fun `REQ-MEAL-094 all chosen diets must match`() {
        val recipes =
            listOf(
                diet("beides", Diet.VEGETARIAN, Diet.GLUTEN_FREE),
                diet("nur vegetarisch", Diet.VEGETARIAN),
                diet("nur glutenfrei", Diet.GLUTEN_FREE),
                diet("ungeprüft"),
            )
        val filter = RecipeFilter(diets = setOf(Diet.VEGETARIAN, Diet.GLUTEN_FREE))

        assertEquals(listOf("beides"), names(filter = filter, recipes = recipes))
    }

    @Test
    fun `REQ-MEAL-094 a diet alone makes the filter active`() {
        assertTrue(RecipeFilter(diets = setOf(Diet.VEGAN)).isActive)
    }

    @Test
    fun `REQ-MEAL-094 only lactose and gluten hide unchecked recipes`() {
        assertTrue(RecipeFilter(diets = setOf(Diet.LACTOSE_FREE)).hidesUnchecked)
        assertTrue(RecipeFilter(diets = setOf(Diet.GLUTEN_FREE)).hidesUnchecked)
        assertFalse(RecipeFilter(diets = setOf(Diet.VEGETARIAN, Diet.VEGAN)).hidesUnchecked)
        assertFalse(RecipeFilter().hidesUnchecked)
    }
}
