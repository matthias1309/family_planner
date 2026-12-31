package de.familyplanner.android.feature.meals.domain.recipe

import kotlin.test.Test
import kotlin.test.assertEquals

class MainIngredientSuggestionTest {
    private fun check(
        expected: Set<MainIngredient>,
        vararg names: String,
    ) = assertEquals(expected, suggestMainIngredients(names.toList()), names.joinToString())

    @Test
    fun `REQ-MEAL-087 suggests the matching group`() {
        check(setOf(MainIngredient.PASTA), "Vollkornspaghetti")
        check(setOf(MainIngredient.PASTA), "Reisnudeln")
        check(setOf(MainIngredient.FISH), "Thunfisch in Öl")
        check(setOf(MainIngredient.LEGUMES), "Bohnen in Tomatensauce")
        check(setOf(MainIngredient.VEGETABLES), "grüne Bohnen")
        check(setOf(MainIngredient.VEGETABLES), "gehackte Tomaten")
        check(setOf(MainIngredient.VEGETABLES), "Fleischtomaten")
        check(setOf(MainIngredient.DOUGH), "Weizentortillas")
        check(setOf(MainIngredient.MEAT), "Hackfleisch")
        check(setOf(MainIngredient.POTATOES), "Süßkartoffeln")
        check(setOf(MainIngredient.RICE), "Basmatireis")
    }

    @Test
    fun `REQ-MEAL-087 side words suggest nothing`() {
        listOf("Preiselbeeren", "Knoblauch", "Reisessig", "Gemüsebrühe", "Paprikapulver", "Tomatenmark", "Paniermehl")
            .forEach { check(emptySet(), it) }
        check(emptySet(), "Apfel", "Zucker")
    }

    @Test
    fun `REQ-MEAL-087 vegetables only count without another group`() {
        check(setOf(MainIngredient.PASTA), "Vollkornspaghetti", "Salz", "Lauch")
        check(setOf(MainIngredient.VEGETABLES), "Lauch", "Möhren")
    }

    @Test
    fun `REQ-MEAL-087 at most two in ingredient order`() {
        check(setOf(MainIngredient.MEAT, MainIngredient.RICE), "Hähnchenbrust", "Reis", "Paprika")
        check(setOf(MainIngredient.PASTA, MainIngredient.FISH), "Penne", "Lachs", "Speck")
    }
}
