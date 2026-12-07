package de.familyplanner.android.feature.meals.ui

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.feature.meals.domain.recipe.ImportRecipeUseCase
import de.familyplanner.android.feature.meals.domain.recipe.SourceResult
import de.familyplanner.android.feature.meals.fakes.CARBONARA_IMAGE_URL
import de.familyplanner.android.feature.meals.fakes.CARBONARA_URL
import de.familyplanner.android.feature.meals.fakes.FakeImageDownloader
import de.familyplanner.android.feature.meals.fakes.FakeImageShrinker
import de.familyplanner.android.feature.meals.fakes.FakeLocalPhotos
import de.familyplanner.android.feature.meals.fakes.FakeRecipeImageRepository
import de.familyplanner.android.feature.meals.fakes.FakeRecipeRepository
import de.familyplanner.android.feature.meals.fakes.FakeRecipeSource
import de.familyplanner.android.feature.meals.fakes.carbonara
import de.familyplanner.android.feature.meals.fakes.carbonaraSource
import de.familyplanner.android.feature.meals.fakes.parentSession
import de.familyplanner.android.feature.meals.fakes.recipeImageUseCases
import de.familyplanner.android.feature.meals.fakes.recipeUseCases
import de.familyplanner.android.feature.meals.ui.recipe.ImageChoice
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditArgs
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditEvent
import de.familyplanner.android.feature.meals.ui.recipe.RecipeEditViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RecipeImageViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val recipes = FakeRecipeRepository()
    private val source = FakeRecipeSource()
    private val images = FakeRecipeImageRepository()
    private val downloader = FakeImageDownloader()
    private val shrinker = FakeImageShrinker()
    private val photos = FakeLocalPhotos()

    private fun viewModel(args: RecipeEditArgs) =
        RecipeEditViewModel(
            args,
            InMemorySessionStore(parentSession),
            recipeUseCases(recipes),
            ImportRecipeUseCase(source),
            recipeImageUseCases(images, downloader, shrinker, photos),
        )

    private fun imported() = viewModel(RecipeEditArgs(importText = CARBONARA_URL))

    private fun editing(imageId: String? = "img-old"): RecipeEditViewModel {
        recipes.recipeResult = { ApiResult.Success(carbonara.copy(id = it, imageId = imageId)) }
        return viewModel(RecipeEditArgs("r-1"))
    }

    private fun RecipeEditViewModel.chosenImage() = String(assertIs<ImageChoice.New>(state.value.imageChoice).jpeg)

    @Test
    fun `REQ-MEAL-075 imported image is shown and uploaded after save`() {
        val viewModel = imported()
        assertEquals("small:$CARBONARA_IMAGE_URL", viewModel.chosenImage())
        assertTrue(images.uploaded.isEmpty())

        viewModel.onEvent(RecipeEditEvent.Save)

        assertEquals(listOf("r-new" to "small:$CARBONARA_IMAGE_URL"), images.uploaded)
        assertTrue(viewModel.state.value.isDone)
    }

    @Test
    fun `REQ-MEAL-075 saving waits for the imported image`() {
        downloader.gate = CompletableDeferred()
        val viewModel = imported()

        assertTrue(viewModel.state.value.isPreparingImage)
        assertFalse(viewModel.state.value.canSave)

        downloader.gate?.complete(Unit)
        assertFalse(viewModel.state.value.isPreparingImage)
        assertTrue(viewModel.state.value.canSave)
    }

    @Test
    fun `REQ-MEAL-075 image upload failure keeps recipe and warns without a second save`() {
        images.uploadResult = ApiResult.Failure(AppError.Network)
        val viewModel = imported()

        viewModel.onEvent(RecipeEditEvent.Save)

        assertTrue(viewModel.state.value.imageWarning)
        assertFalse(viewModel.state.value.isDone)
        assertFalse(viewModel.state.value.canSave)
        viewModel.onEvent(RecipeEditEvent.Save)
        assertEquals(1, recipes.created.size)

        viewModel.onEvent(RecipeEditEvent.ImageWarningAcknowledged)
        assertTrue(viewModel.state.value.isDone)
    }

    @Test
    fun `REQ-MEAL-075 removing imported image saves without image`() {
        val viewModel = imported()

        viewModel.onEvent(RecipeEditEvent.RemoveImage)
        viewModel.onEvent(RecipeEditEvent.Save)

        assertFalse(viewModel.state.value.hasImage)
        assertTrue(images.uploaded.isEmpty())
        assertTrue(images.deleted.isEmpty())
        assertTrue(viewModel.state.value.isDone)
    }

    @Test
    fun `REQ-MEAL-075 page without image imports as before`() {
        source.result = SourceResult.Found(carbonaraSource.copy(imageUrl = null))
        val viewModel = imported()

        viewModel.onEvent(RecipeEditEvent.Save)

        assertTrue(downloader.requested.isEmpty())
        assertFalse(viewModel.state.value.imageError)
        assertTrue(images.uploaded.isEmpty())
        assertTrue(viewModel.state.value.isDone)
    }

    @Test
    fun `REQ-MEAL-075 unreadable page image is reported and the recipe can be saved`() {
        downloader.fails = true
        val viewModel = imported()

        assertTrue(viewModel.state.value.imageError)
        assertFalse(viewModel.state.value.hasImage)
        viewModel.onEvent(RecipeEditEvent.Save)
        assertEquals(1, recipes.created.size)
        assertTrue(viewModel.state.value.isDone)
    }

    @Test
    fun `REQ-MEAL-075 second import without image drops the first image`() {
        val viewModel = imported()
        source.result = SourceResult.Found(carbonaraSource.copy(imageUrl = null))

        viewModel.onEvent(RecipeEditEvent.Import)

        assertFalse(viewModel.state.value.hasImage)
    }

    @Test
    fun `REQ-MEAL-076 a photo picked while the page image loads wins`() {
        downloader.gate = CompletableDeferred()
        val viewModel = imported()

        viewModel.onEvent(RecipeEditEvent.PhotoPicked("content://photo/1"))
        downloader.gate?.complete(Unit)

        assertEquals("small:content://photo/1", viewModel.chosenImage())
        assertFalse(viewModel.state.value.isPreparingImage)
    }

    @Test
    fun `REQ-MEAL-076 a later import keeps the own photo`() {
        val viewModel = viewModel(RecipeEditArgs())
        viewModel.onEvent(RecipeEditEvent.PhotoPicked("content://photo/1"))
        viewModel.onEvent(RecipeEditEvent.SourceUrlChanged(CARBONARA_URL))

        viewModel.onEvent(RecipeEditEvent.Import)

        assertEquals("small:content://photo/1", viewModel.chosenImage())
        assertTrue(downloader.requested.isEmpty())
    }

    @Test
    fun `REQ-MEAL-076 an import finishing after the photo keeps the photo`() {
        // Nach Prozessende läuft der Import neu, während das Kamerafoto schon ankommt.
        source.gate = CompletableDeferred()
        val viewModel = imported()

        viewModel.onEvent(RecipeEditEvent.PhotoPicked("content://photo/1"))
        source.gate?.complete(Unit)

        assertEquals("small:content://photo/1", viewModel.chosenImage())
        assertEquals(4, viewModel.state.value.servings)
    }

    @Test
    fun `REQ-MEAL-076 after removing the own photo an import brings the page image`() {
        val viewModel = viewModel(RecipeEditArgs())
        viewModel.onEvent(RecipeEditEvent.PhotoPicked("content://photo/1"))
        viewModel.onEvent(RecipeEditEvent.RemoveImage)
        viewModel.onEvent(RecipeEditEvent.SourceUrlChanged(CARBONARA_URL))

        viewModel.onEvent(RecipeEditEvent.Import)

        assertEquals("small:$CARBONARA_IMAGE_URL", viewModel.chosenImage())
    }

    @Test
    fun `REQ-MEAL-076 an unreadable photo does not block the page image`() {
        shrinker.fails = true
        val viewModel = viewModel(RecipeEditArgs())
        viewModel.onEvent(RecipeEditEvent.PhotoPicked("content://photo/1"))
        shrinker.fails = false
        viewModel.onEvent(RecipeEditEvent.SourceUrlChanged(CARBONARA_URL))

        viewModel.onEvent(RecipeEditEvent.Import)

        assertEquals("small:$CARBONARA_IMAGE_URL", viewModel.chosenImage())
    }

    @Test
    fun `REQ-MEAL-076 existing image is kept when only the text changes`() {
        val viewModel = editing()
        assertEquals("img-old", viewModel.state.value.imageId)
        assertTrue(viewModel.state.value.hasImage)

        viewModel.onEvent(RecipeEditEvent.NameChanged("Neu"))
        viewModel.onEvent(RecipeEditEvent.Save)

        assertTrue(images.uploaded.isEmpty())
        assertTrue(images.deleted.isEmpty())
        assertTrue(viewModel.state.value.isDone)
    }

    @Test
    fun `REQ-MEAL-076 picked photo replaces existing image`() {
        val viewModel = editing()

        viewModel.onEvent(RecipeEditEvent.PhotoPicked("content://photo/1"))
        viewModel.onEvent(RecipeEditEvent.Save)

        assertEquals(listOf("r-1" to "small:content://photo/1"), images.uploaded)
        assertEquals(listOf("content://photo/1"), photos.discarded)
    }

    @Test
    fun `REQ-MEAL-076 unreadable photo keeps the previous image`() {
        shrinker.fails = true
        val viewModel = editing()

        viewModel.onEvent(RecipeEditEvent.PhotoPicked("content://photo/1"))

        assertTrue(viewModel.state.value.imageError)
        assertEquals(ImageChoice.Keep, viewModel.state.value.imageChoice)
        assertTrue(viewModel.state.value.hasImage)
    }

    @Test
    fun `REQ-MEAL-076 remove deletes existing image`() {
        val viewModel = editing()

        viewModel.onEvent(RecipeEditEvent.RemoveImage)
        assertFalse(viewModel.state.value.hasImage)
        viewModel.onEvent(RecipeEditEvent.Save)

        assertEquals(listOf("r-1"), images.deleted)
        assertTrue(viewModel.state.value.isDone)
    }

    @Test
    fun `REQ-MEAL-076 failed delete keeps the recipe and warns`() {
        images.deleteResult = ApiResult.Failure(AppError.Forbidden)
        val viewModel = editing()

        viewModel.onEvent(RecipeEditEvent.RemoveImage)
        viewModel.onEvent(RecipeEditEvent.Save)

        assertTrue(viewModel.state.value.imageWarning)
        assertEquals(1, recipes.updated.size)
    }

    @Test
    fun `REQ-MEAL-076 failed recipe save uploads nothing`() {
        recipes.updateResult = ApiResult.Failure(AppError.Network)
        val viewModel = editing()

        viewModel.onEvent(RecipeEditEvent.PhotoPicked("content://photo/1"))
        viewModel.onEvent(RecipeEditEvent.Save)

        assertTrue(images.uploaded.isEmpty())
        assertEquals(AppError.Network, viewModel.state.value.error)
    }
}
