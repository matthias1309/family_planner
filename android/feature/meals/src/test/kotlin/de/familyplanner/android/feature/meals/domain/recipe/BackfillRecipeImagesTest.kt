package de.familyplanner.android.feature.meals.domain.recipe

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.feature.meals.fakes.FakeImageDownloader
import de.familyplanner.android.feature.meals.fakes.FakeImageShrinker
import de.familyplanner.android.feature.meals.fakes.FakeLocalPhotos
import de.familyplanner.android.feature.meals.fakes.FakeRecipeImageRepository
import de.familyplanner.android.feature.meals.fakes.FakeRecipeRepository
import de.familyplanner.android.feature.meals.fakes.carbonara
import de.familyplanner.android.feature.meals.fakes.carbonaraSource
import de.familyplanner.android.feature.meals.fakes.parentSession
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BackfillRecipeImagesTest {
    private val repository = FakeRecipeRepository()
    private val images = FakeRecipeImageRepository()
    private val downloader = FakeImageDownloader()
    private val results = mutableMapOf<String, SourceResult>()
    private val sources = mutableMapOf<String, String?>()
    private val readUrls = mutableListOf<String>()

    private val source =
        object : RecipeSource {
            override suspend fun read(url: String): SourceResult {
                readUrls += url
                return results[url] ?: SourceResult.NotFound
            }
        }

    private val cache = RecipeListCache(InMemorySessionStore(parentSession))

    private val backfill =
        BackfillRecipeImagesUseCase(
            LoadRecipesUseCase(repository, cache),
            LoadRecipeUseCase(repository),
            source,
            PrepareRecipeImageUseCase(downloader, FakeImageShrinker(), FakeLocalPhotos()),
            SetRecipeImageUseCase(images, cache),
        )

    init {
        repository.listResult = ApiResult.Success(emptyList())
    }

    private fun recipe(
        id: String,
        name: String,
        url: String?,
        imageId: String? = null,
    ) {
        sources[id] = url
        val current = (repository.listResult as? ApiResult.Success)?.data.orEmpty()
        repository.listResult = ApiResult.Success(current + RecipeSummary(id, name, 4, imageId))
        repository.recipeResult = { rid -> ApiResult.Success(carbonara.copy(id = rid, sourceUrl = sources[rid])) }
    }

    private fun found(
        url: String,
        imageUrl: String? = "$url/bild.jpg",
    ) {
        results[url] = SourceResult.Found(carbonaraSource.copy(imageUrl = imageUrl))
    }

    private suspend fun run() = backfill().toList()

    private fun List<BackfillProgress>.finished() = last() as BackfillProgress.Finished

    @Test
    fun `REQ-MEAL-078 only recipes without image and with source are fetched`() =
        runTest {
            recipe("r-1", "Mit Bild", "https://a/1", imageId = "img-1")
            recipe("r-2", "Ohne Quelle", null)
            recipe("r-3", "Ohne Bild", "https://a/3")
            found("https://a/3")

            val finished = run().finished()

            assertEquals(1, finished.added)
            assertEquals(listOf("https://a/3"), readUrls)
            assertEquals(listOf("r-3"), images.uploaded.map { it.first })
            assertEquals(listOf(BackfillMiss("r-2", "Ohne Quelle", BackfillFailure.NO_SOURCE)), finished.misses)
        }

    @Test
    fun `REQ-MEAL-078 progress counts up and recipes with image stay untouched`() =
        runTest {
            recipe("r-1", "Bereits", "https://a/1", imageId = "img-1")
            recipe("r-2", "Anna", "https://a/2")
            recipe("r-3", "Berta", "https://a/3")
            found("https://a/2")
            found("https://a/3")

            val progress = run()

            val running = progress.filterIsInstance<BackfillProgress.Running>()
            assertEquals(listOf(BackfillProgress.Running(0, 2, "Anna", 0), BackfillProgress.Running(1, 2, "Berta", 1)), running)
            assertEquals(2, progress.finished().added)
            assertTrue(images.uploaded.none { it.first == "r-1" })
        }

    @Test
    fun `REQ-MEAL-079 misses carry reasons (no source, unreachable, no image, unreadable)`() =
        runTest {
            recipe("r-1", "A ohne Quelle", " ")
            recipe("r-2", "B unerreichbar", "https://a/2")
            recipe("r-3", "C ohne Bild", "https://a/3")
            recipe("r-4", "D keine Seite", "https://a/4")
            recipe("r-5", "E unlesbar", "https://a/5")
            results["https://a/2"] = SourceResult.Unreachable
            found("https://a/3", imageUrl = null)
            found("https://a/5")
            downloader.fails = true

            val misses = run().finished().misses

            assertEquals(
                listOf(
                    BackfillFailure.NO_SOURCE,
                    BackfillFailure.UNREACHABLE,
                    BackfillFailure.NO_IMAGE,
                    BackfillFailure.NO_IMAGE,
                    BackfillFailure.IMAGE_UNREADABLE,
                ),
                misses.map { it.reason },
            )
        }

    @Test
    fun `REQ-MEAL-078 upload failure other than network is a miss and the run continues`() =
        runTest {
            recipe("r-1", "Anna", "https://a/1")
            recipe("r-2", "Berta", "https://a/2")
            found("https://a/1")
            found("https://a/2")
            images.uploadResult = ApiResult.Failure(AppError.Server)

            val finished = run().finished()

            assertEquals(0, finished.added)
            assertEquals(listOf(BackfillFailure.UPLOAD_FAILED, BackfillFailure.UPLOAD_FAILED), finished.misses.map { it.reason })
        }

    @Test
    fun `REQ-MEAL-079 failed recipe is tried again in the next run`() =
        runTest {
            recipe("r-1", "Anna", "https://a/1")
            results["https://a/1"] = SourceResult.Unreachable
            assertEquals(1, run().finished().misses.size)

            found("https://a/1")
            val second = run().finished()

            assertEquals(1, second.added)
            assertTrue(second.misses.isEmpty())
        }

    @Test
    fun `REQ-MEAL-078 network loss to the Pi stops the run and keeps uploaded images`() =
        runTest {
            recipe("r-1", "Anna", "https://a/1")
            recipe("r-2", "Berta", "https://a/2")
            recipe("r-3", "Carla", "https://a/3")
            found("https://a/1")
            found("https://a/2")
            found("https://a/3")
            var uploads = 0
            val flaky =
                object : RecipeImageRepository {
                    override suspend fun upload(
                        recipeId: String,
                        jpeg: ByteArray,
                    ) = if (++uploads == 1) ApiResult.Success("img") else ApiResult.Failure(AppError.Network)

                    override suspend fun delete(recipeId: String) = ApiResult.Success(Unit)
                }
            val useCase =
                BackfillRecipeImagesUseCase(
                    LoadRecipesUseCase(repository, cache),
                    LoadRecipeUseCase(repository),
                    source,
                    PrepareRecipeImageUseCase(downloader, FakeImageShrinker(), FakeLocalPhotos()),
                    SetRecipeImageUseCase(flaky, cache),
                )

            val last = useCase().toList().last()

            assertEquals(BackfillProgress.Failed(AppError.Network, added = 1), last)
            assertEquals(2, uploads)
            assertEquals(2, readUrls.size)
        }

    @Test
    fun `REQ-MEAL-078 list failure ends the run with the error`() =
        runTest {
            repository.listResult = ApiResult.Failure(AppError.Network)

            val last = run().last()

            assertEquals(BackfillProgress.Failed(AppError.Network, added = 0), last)
        }

    @Test
    fun `REQ-MEAL-078 no candidates finishes immediately`() =
        runTest {
            recipe("r-1", "Bereits", "https://a/1", imageId = "img-1")

            val progress = run()

            assertEquals(1, progress.size)
            assertIs<BackfillProgress.Finished>(progress.single())
            assertEquals(0, progress.finished().added)
        }
}
