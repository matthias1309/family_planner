package de.familyplanner.android.feature.meals.domain.recipe

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.feature.meals.fakes.FakeImageDownloader
import de.familyplanner.android.feature.meals.fakes.FakeImageShrinker
import de.familyplanner.android.feature.meals.fakes.FakeLocalPhotos
import de.familyplanner.android.feature.meals.fakes.FakeRecipeImageRepository
import de.familyplanner.android.feature.meals.fakes.FakeRecipeRepository
import de.familyplanner.android.feature.meals.fakes.parentSession
import de.familyplanner.android.feature.meals.fakes.recipeImageUseCases
import de.familyplanner.android.feature.meals.fakes.shrunk
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RecipeImageUseCasesTest {
    private val repository = FakeRecipeImageRepository()
    private val downloader = FakeImageDownloader()
    private val shrinker = FakeImageShrinker()
    private val photos = FakeLocalPhotos()
    private val cache = RecipeListCache(InMemorySessionStore(parentSession))
    private val images = recipeImageUseCases(repository, downloader, shrinker, photos, cache)

    private fun fillCache(imageId: String?) = cache.write(cache.ticket(), listOf(RecipeSummary("r-1", "A", 4, imageId)))

    private fun cachedImageId() = cache.read()?.single()?.imageId

    @Test
    fun `REQ-MEAL-077 downloaded image is shrunk`() =
        runTest {
            assertContentEquals(shrunk("https://cdn.example/a.jpg"), images.prepare.fromUrl("https://cdn.example/a.jpg"))
        }

    @Test
    fun `REQ-MEAL-077 unreadable download or image gives nothing`() =
        runTest {
            downloader.fails = true
            assertNull(images.prepare.fromUrl("https://cdn.example/a.jpg"))

            downloader.fails = false
            shrinker.fails = true
            assertNull(images.prepare.fromUrl("https://cdn.example/a.jpg"))
        }

    @Test
    fun `REQ-MEAL-076 picked photo is shrunk and its temporary file discarded`() =
        runTest {
            assertContentEquals(shrunk("content://photo/1"), images.prepare.fromPhoto("content://photo/1"))
            assertEquals(listOf("content://photo/1"), photos.discarded)
        }

    @Test
    fun `REQ-MEAL-076 temporary file is discarded even if unreadable`() =
        runTest {
            shrinker.fails = true

            assertNull(images.prepare.fromPhoto("content://photo/1"))
            assertEquals(listOf("content://photo/1"), photos.discarded)
        }

    @Test
    fun `REQ-MEAL-071 upload updates the image id in the remembered list`() =
        runTest {
            fillCache(null)

            images.set("r-1", shrunk("x"))

            assertEquals("img-new", cachedImageId())
        }

    @Test
    fun `REQ-MEAL-076 failed upload keeps the remembered image`() =
        runTest {
            fillCache("img-old")
            repository.uploadResult = ApiResult.Failure(AppError.Network)

            images.set("r-1", shrunk("x"))

            assertEquals("img-old", cachedImageId())
        }

    @Test
    fun `REQ-MEAL-076 delete removes the image from the remembered list`() =
        runTest {
            fillCache("img-old")

            images.delete("r-1")

            assertNull(cachedImageId())
        }

    @Test
    fun `REQ-MEAL-076 failed delete keeps the remembered image`() =
        runTest {
            fillCache("img-old")
            repository.deleteResult = ApiResult.Failure(AppError.Forbidden)

            images.delete("r-1")

            assertEquals("img-old", cachedImageId())
        }

    @Test
    fun `REQ-MEAL-071 saving a recipe keeps its image in the remembered list`() =
        runTest {
            fillCache("img-1")
            val recipes = FakeRecipeRepository()
            recipes.updateResult = ApiResult.Success(Recipe("r-1", "B", 4, emptyList(), emptyList(), null, "p-1", imageId = "img-1"))

            SaveRecipeUseCase(recipes, cache)("r-1", RecipeInput("B", 4, "Salz", "", ""))

            assertEquals("img-1", cachedImageId())
        }
}
