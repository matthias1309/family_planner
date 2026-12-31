package de.familyplanner.android.feature.meals.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import coil3.ColorImage
import coil3.ImageLoader
import coil3.test.FakeImageLoaderEngine
import de.familyplanner.android.core.ui.theme.FamilyPlannerTheme
import de.familyplanner.android.feature.meals.domain.plan.Dish
import de.familyplanner.android.feature.meals.domain.plan.PlannedDay
import de.familyplanner.android.feature.meals.domain.plan.WeekPlanSnapshot
import de.familyplanner.android.feature.meals.domain.recipe.RecipeSummary
import de.familyplanner.android.feature.meals.fakes.carbonara
import de.familyplanner.android.feature.meals.fakes.thisWeek
import de.familyplanner.android.feature.meals.ui.image.LocalRecipeImages
import de.familyplanner.android.feature.meals.ui.image.RECIPE_IMAGE_TAG
import de.familyplanner.android.feature.meals.ui.image.RECIPE_PLACEHOLDER_TAG
import de.familyplanner.android.feature.meals.ui.image.RecipeImages
import de.familyplanner.android.feature.meals.ui.plan.WeekPlanScreen
import de.familyplanner.android.feature.meals.ui.plan.WeekPlanUiState
import de.familyplanner.android.feature.meals.ui.recipe.ImageChoice
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditEvent
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditScreen
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditUiState
import de.familyplanner.android.feature.meals.ui.recipe.RecipeScreen
import de.familyplanner.android.feature.meals.ui.recipe.RecipeUiState
import de.familyplanner.android.feature.meals.ui.recipes.RecipeListScreen
import de.familyplanner.android.feature.meals.ui.recipes.RecipeListUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import kotlin.test.assertEquals

private const val BASE_URL = "https://planner.test/"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RecipeImageScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val requested = mutableListOf<String>()

    private val images: RecipeImages =
        ApplicationProvider.getApplicationContext<Context>().let { context ->
            val engine =
                FakeImageLoaderEngine
                    .Builder()
                    .intercept({ data -> requested.add(data.toString()).let { false } }, ColorImage())
                    .default(ColorImage())
                    .build()
            RecipeImages(ImageLoader.Builder(context).components { add(engine) }.build(), BASE_URL)
        }

    private fun show(content: @Composable () -> Unit) =
        compose.setContent {
            FamilyPlannerTheme { CompositionLocalProvider(LocalRecipeImages provides images) { content() } }
        }

    private fun count(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true)

    private val withImage = RecipeSummary("r-1", "Carbonara", 4, "img-1")
    private val withoutImage = RecipeSummary("r-2", "Quesadilla", 4)

    private fun showList(pick: Boolean) =
        show { RecipeListScreen(RecipeListUiState(recipes = listOf(withImage, withoutImage), pick = pick), {}, {}, {}, {}, {}, {}) }

    @Test
    fun `REQ-MEAL-070 picker rows show thumbnail or placeholder`() {
        showList(pick = true)

        count(RECIPE_IMAGE_TAG).assertCountEquals(1)
        count(RECIPE_PLACEHOLDER_TAG).assertCountEquals(1)
        assertEquals(listOf("${BASE_URL}api/v1/meals/recipes/r-1/image?v=img-1"), requested.distinct())
    }

    @Test
    fun `REQ-MEAL-071 recipe list rows show thumbnail or placeholder`() {
        showList(pick = false)

        count(RECIPE_IMAGE_TAG).assertCountEquals(1)
        count(RECIPE_PLACEHOLDER_TAG).assertCountEquals(1)
    }

    @Test
    fun `REQ-MEAL-072 recipe view shows header image`() {
        show { RecipeScreen(RecipeUiState(recipe = carbonara.copy(imageId = "img-1"), isLoading = false), {}, {}, {}) }

        count(RECIPE_IMAGE_TAG).assertCountEquals(1)
        compose.onNodeWithText(carbonara.name).assertIsDisplayed()
    }

    @Test
    fun `REQ-MEAL-074 recipe without image shows placeholder`() {
        show { RecipeScreen(RecipeUiState(recipe = carbonara, isLoading = false), {}, {}, {}) }

        count(RECIPE_PLACEHOLDER_TAG).assertCountEquals(1)
        assertEquals(emptyList(), requested)
    }

    private fun showPlan(dish: Dish) {
        val days = (0L..6L).map { PlannedDay(thisWeek.plusDays(it), dish.takeIf { _ -> it == 0L }, "Anna".takeIf { _ -> it == 0L }) }
        val state =
            WeekPlanUiState(
                thisWeek,
                LocalDate.of(2026, 10, 17),
                WeekPlanSnapshot(thisWeek, days, Instant.EPOCH),
                planWeek = thisWeek.plusWeeks(2),
            )
        show { WeekPlanScreen(state, {}, {}, {}, {}) }
    }

    @Test
    fun `REQ-MEAL-073 dish from recipe shows image and open days show none`() {
        showPlan(Dish("d-1", thisWeek, "p-1", "Spaghetti", emptyList(), recipeId = "r-1", recipeImageId = "img-1"))

        count(RECIPE_IMAGE_TAG).assertCountEquals(1)
        count(RECIPE_PLACEHOLDER_TAG).assertCountEquals(0)
    }

    @Test
    fun `REQ-MEAL-074 dish without recipe shows placeholder`() {
        showPlan(Dish("d-1", thisWeek, "p-1", "Spaghetti", emptyList()))

        count(RECIPE_IMAGE_TAG).assertCountEquals(0)
        count(RECIPE_PLACEHOLDER_TAG).assertCountEquals(1)
    }

    private val events = mutableListOf<RecipeEditEvent>()

    private fun showEditor(state: RecipeEditUiState) = show { RecipeEditScreen(state, { events += it }, {}) }

    private fun editState() = RecipeEditUiState(recipeId = "r-1", name = "Curry", ingredientsText = "Reis")

    @Test
    fun `REQ-MEAL-076 editor without image offers camera and gallery but no removal`() {
        showEditor(editState())

        compose.onNodeWithText("Foto aufnehmen").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Foto wählen").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("Bild entfernen").assertDoesNotExist()
    }

    @Test
    fun `REQ-MEAL-076 editor shows the existing image and reports removal`() {
        showEditor(editState().copy(imageId = "img-1"))

        count(RECIPE_IMAGE_TAG).assertCountEquals(1)
        compose.onNodeWithText("Bild entfernen").performScrollTo().performClick()

        assertEquals(listOf<RecipeEditEvent>(RecipeEditEvent.RemoveImage), events)
    }

    @Test
    fun `REQ-MEAL-075 editor previews the new image`() {
        val bytes = ByteArrayOutputStream()
        Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 80, bytes)

        showEditor(editState().copy(imageChoice = ImageChoice.New(bytes.toByteArray())))

        count(RECIPE_IMAGE_TAG).assertCountEquals(1)
        compose.onNodeWithText("Bild entfernen").assertExists()
    }

    @Test
    fun `REQ-MEAL-075 buttons are locked while an image is prepared`() {
        showEditor(editState().copy(isPreparingImage = true))

        compose.onNodeWithText("Bild wird geladen …").assertExists()
        compose.onNodeWithText("Speichern").performScrollTo().assertIsNotEnabled()
        // Ein langsamer Download lässt sich abbrechen.
        compose.onNodeWithText("Bild entfernen").performScrollTo().assertIsEnabled()
    }

    @Test
    fun `REQ-MEAL-075 editor cannot be left while saving`() {
        showEditor(editState().copy(isBusy = true))

        compose.onNodeWithText("Abbrechen").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `REQ-MEAL-075 unreadable image is reported`() {
        showEditor(editState().copy(imageError = true))

        compose.onNodeWithText("Bild konnte nicht gelesen werden.").assertExists()
    }

    @Test
    fun `REQ-MEAL-075 saved recipe with failed image asks for acknowledgement`() {
        showEditor(editState().copy(imageWarning = true))

        compose.onNodeWithText("Rezept gespeichert, Bild konnte nicht übernommen werden.").assertIsDisplayed()
        compose.onNodeWithText("OK").performClick()

        assertEquals(listOf<RecipeEditEvent>(RecipeEditEvent.ImageWarningAcknowledged), events)
    }
}
