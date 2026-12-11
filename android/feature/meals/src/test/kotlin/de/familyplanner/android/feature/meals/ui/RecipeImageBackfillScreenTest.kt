package de.familyplanner.android.feature.meals.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.theme.FamilyPlannerTheme
import de.familyplanner.android.feature.meals.domain.recipe.BackfillFailure
import de.familyplanner.android.feature.meals.domain.recipe.BackfillMiss
import de.familyplanner.android.feature.meals.ui.recipes.RecipeImageBackfillEvent
import de.familyplanner.android.feature.meals.ui.recipes.RecipeImageBackfillScreen
import de.familyplanner.android.feature.meals.ui.recipes.RecipeImageBackfillUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class RecipeImageBackfillScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<RecipeImageBackfillEvent>()
    private val opened = mutableListOf<String>()

    private fun show(state: RecipeImageBackfillUiState) =
        compose.setContent {
            FamilyPlannerTheme { RecipeImageBackfillScreen(state, { events += it }, { opened += it }, {}) }
        }

    @Test
    fun `REQ-MEAL-078 running shows progress and cancel`() {
        show(RecipeImageBackfillUiState(running = true, done = 8, total = 12, currentName = "Lauch-Carbonara", added = 7))

        compose.onNodeWithText("Lade Bild für „Lauch-Carbonara“").assertIsDisplayed()
        compose.onNodeWithText("8 von 12").assertIsDisplayed()
        compose.onNodeWithText("Abbrechen").performClick()
        assertEquals(listOf<RecipeImageBackfillEvent>(RecipeImageBackfillEvent.Cancel), events)
    }

    @Test
    fun `REQ-MEAL-079 finished run lists recipes without image with reason`() {
        val misses =
            listOf(
                BackfillMiss("r-1", "Linsensuppe", BackfillFailure.NO_SOURCE),
                BackfillMiss("r-2", "Pizza", BackfillFailure.NO_IMAGE),
            )
        show(RecipeImageBackfillUiState(added = 9, misses = misses, finished = true, total = 11, done = 11))

        compose.onNodeWithText("9 Bilder ergänzt, 2 ohne Bild").assertIsDisplayed()
        compose.onNodeWithText("Linsensuppe – keine Quelle").assertIsDisplayed()
        compose.onNodeWithText("Pizza – kein Bild gefunden").performClick()
        assertEquals(listOf("r-2"), opened)
    }

    @Test
    fun `REQ-MEAL-079 retry is offered after the run`() {
        show(RecipeImageBackfillUiState(added = 0, finished = true))

        compose.onNodeWithText("Alle Rezepte haben ein Bild.").assertIsDisplayed()
        compose.onNodeWithText("Erneut versuchen").performClick()
        assertEquals(listOf<RecipeImageBackfillEvent>(RecipeImageBackfillEvent.Retry), events)
    }

    @Test
    fun `REQ-MEAL-078 failed run shows added count without a misleading miss count`() {
        show(RecipeImageBackfillUiState(added = 2, error = AppError.Network))

        compose.onNodeWithText("2 Bilder ergänzt").assertIsDisplayed()
    }
}
