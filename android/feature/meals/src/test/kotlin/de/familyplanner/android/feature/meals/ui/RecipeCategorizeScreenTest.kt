package de.familyplanner.android.feature.meals.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.theme.FamilyPlannerTheme
import de.familyplanner.android.feature.meals.domain.recipe.Diet
import de.familyplanner.android.feature.meals.domain.recipe.MainIngredient
import de.familyplanner.android.feature.meals.domain.recipe.MealType
import de.familyplanner.android.feature.meals.domain.recipe.RecipeCategories
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSummary
import de.familyplanner.android.feature.meals.ui.recipes.RecipeCategorizeEvent
import de.familyplanner.android.feature.meals.ui.recipes.RecipeCategorizeScreen
import de.familyplanner.android.feature.meals.ui.recipes.RecipeCategorizeUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class RecipeCategorizeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<RecipeCategorizeEvent>()
    private var done = 0

    private val spaghetti = RecipeSummary("r-1", "Spaghetti", 4, categorized = false, ingredientNames = listOf("Spaghetti", "Salz"))
    private val running =
        RecipeCategorizeUiState(
            queue = listOf(spaghetti, spaghetti.copy(id = "r-2")),
            categories = RecipeCategories(setOf(MealType.MAIN), setOf(MainIngredient.PASTA)),
            isSuggestion = true,
        )

    private fun show(state: RecipeCategorizeUiState) =
        compose.setContent { FamilyPlannerTheme { RecipeCategorizeScreen(state, { events += it }, { done++ }) } }

    private fun node(
        text: String,
        substring: Boolean = false,
    ) = compose.onNodeWithText(text, substring = substring)

    @Test
    fun `REQ-MEAL-092 shows progress recipe ingredients and preselection`() {
        show(running)

        node("1 von 2").assertExists()
        node("Spaghetti").assertExists()
        node("Spaghetti, Salz").assertExists()
        node("Hauptspeise").assertIsSelected()
        node("Nudeln").assertIsSelected()
    }

    @Test
    fun `REQ-MEAL-087 suggestion is marked`() {
        show(running)

        node("Vorschlag").assertExists()
    }

    @Test
    fun `REQ-MEAL-087 stored choice has no suggestion mark`() {
        show(running.copy(isSuggestion = false))

        node("Vorschlag").assertDoesNotExist()
    }

    @Test
    fun `REQ-MEAL-092 buttons and chips report events`() {
        show(running)

        node("Nachspeise").performScrollTo().performClick()
        node("Fleisch").performScrollTo().performClick()
        node("Bestätigen").performScrollTo().performClick()
        node("Überspringen").performScrollTo().performClick()
        node("Zurück").performScrollTo().performClick()

        assertEquals(
            listOf(
                RecipeCategorizeEvent.MealTypeToggled(MealType.DESSERT),
                RecipeCategorizeEvent.MainIngredientToggled(MainIngredient.MEAT),
                RecipeCategorizeEvent.Confirm,
                RecipeCategorizeEvent.Skip,
            ),
            events,
        )
        assertEquals(1, done)
    }

    @Test
    fun `REQ-MEAL-092 confirm is disabled without a meal type`() {
        show(running.copy(categories = RecipeCategories(emptySet())))

        node("Bestätigen").assertIsNotEnabled()
        node("Überspringen").assertIsEnabled()
    }

    @Test
    fun `REQ-MEAL-092 input is locked while saving`() {
        show(running.copy(isBusy = true))

        node("Nachspeise").assertIsNotEnabled()
        node("Fleisch").assertIsNotEnabled()
        node("Überspringen").assertIsNotEnabled()
        node("Zurück").assertIsNotEnabled()
    }

    @Test
    fun `REQ-MEAL-092 save error is shown`() {
        show(running.copy(error = AppError.Network))

        node("Server nicht erreichbar", substring = true).assertExists()
    }

    @Test
    fun `REQ-MEAL-092 finished run names the number of assigned recipes`() {
        show(running.copy(index = 2, saved = 1))

        node("Fertig. 1 Rezept zugeordnet.").assertExists()
        node("Fertig").performClick()
        assertEquals(1, done)
    }

    @Test
    fun `REQ-MEAL-092 finished run with only skips counts zero`() {
        show(running.copy(index = 2))

        node("Fertig. 0 Rezepte zugeordnet.").assertExists()
    }

    @Test
    fun `REQ-MEAL-092 empty queue shows all assigned`() {
        show(RecipeCategorizeUiState())

        node("Alle Rezepte sind zugeordnet.").assertExists()
        node("Fertig").assertExists()
    }

    @Test
    fun `REQ-MEAL-092 load error offers retry`() {
        show(RecipeCategorizeUiState(loadError = AppError.Network))

        node("Erneut versuchen").performClick()
        node("Alle Rezepte sind zugeordnet.").assertDoesNotExist()
        assertEquals(listOf<RecipeCategorizeEvent>(RecipeCategorizeEvent.Retry), events)
    }

    @Test
    fun `REQ-MEAL-092 child sees Nur für Eltern without retry`() {
        show(RecipeCategorizeUiState(loadError = AppError.Forbidden))

        node("Nur für Eltern", substring = true).assertExists()
        node("Erneut versuchen").assertDoesNotExist()
    }

    @Test
    fun `REQ-MEAL-095 diet chips report events`() {
        show(running)

        node("Ernährungsform").assertExists()
        node("Nicht gewählt heißt „nicht geprüft“.").assertExists()
        node("Glutenfrei").performScrollTo().performClick()

        assertEquals(listOf<RecipeCategorizeEvent>(RecipeCategorizeEvent.DietToggled(Diet.GLUTEN_FREE)), events)
    }

    @Test
    fun `REQ-MEAL-095 diet chips lock while saving`() {
        show(running.copy(isBusy = true))

        node("Glutenfrei").assertIsNotEnabled()
    }

    @Test
    fun `REQ-MEAL-093 meat locks vegetarian and vegan in the run`() {
        show(running.copy(categories = RecipeCategories(mainIngredients = setOf(MainIngredient.MEAT))))

        node("Vegetarisch").assertIsNotEnabled()
        node("Vegan").assertIsNotEnabled()
        node("Laktosefrei").assertIsEnabled()
    }
}
