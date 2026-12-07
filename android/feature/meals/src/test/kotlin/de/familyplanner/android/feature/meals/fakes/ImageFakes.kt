package de.familyplanner.android.feature.meals.fakes

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.feature.meals.domain.recipe.DeleteRecipeImageUseCase
import de.familyplanner.android.feature.meals.domain.recipe.ImageDownloader
import de.familyplanner.android.feature.meals.domain.recipe.ImageShrinker
import de.familyplanner.android.feature.meals.domain.recipe.ImageSource
import de.familyplanner.android.feature.meals.domain.recipe.LocalPhotos
import de.familyplanner.android.feature.meals.domain.recipe.PrepareRecipeImageUseCase
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImageRepository
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImageUseCases
import de.familyplanner.android.feature.meals.domain.recipe.RecipeListCache
import de.familyplanner.android.feature.meals.domain.recipe.SetRecipeImageUseCase
import kotlinx.coroutines.CompletableDeferred

/** Kennzeichnet in den Fakes ein „verkleinertes“ Bild: Präfix + Originalinhalt. */
fun shrunk(original: String) = "small:$original".toByteArray()

class FakeImageDownloader : ImageDownloader {
    var fails = false
    val requested = mutableListOf<String>()

    /** Hält den Download zurück (Wettlauf mit einer neuen Auswahl). */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun download(url: String): ByteArray? {
        requested += url
        gate?.await()
        return if (fails) null else url.toByteArray()
    }
}

class FakeImageShrinker : ImageShrinker {
    var fails = false

    override suspend fun shrink(source: ImageSource): ByteArray? =
        source
            .open()
            ?.use { it.readBytes() }
            ?.takeUnless { fails }
            ?.let { shrunk(String(it)) }
}

class FakeLocalPhotos : LocalPhotos {
    val discarded = mutableListOf<String>()

    override fun source(uri: String) = ImageSource { uri.byteInputStream() }

    override fun discard(uri: String) {
        discarded += uri
    }
}

class FakeRecipeImageRepository : RecipeImageRepository {
    var uploadResult: ApiResult<String> = ApiResult.Success("img-new")
    var deleteResult: ApiResult<Unit> = ApiResult.Success(Unit)
    val uploaded = mutableListOf<Pair<String, String>>()
    val deleted = mutableListOf<String>()

    override suspend fun upload(
        recipeId: String,
        jpeg: ByteArray,
    ): ApiResult<String> {
        uploaded += recipeId to String(jpeg)
        return uploadResult
    }

    override suspend fun delete(recipeId: String): ApiResult<Unit> {
        deleted += recipeId
        return deleteResult
    }
}

fun recipeImageUseCases(
    repository: RecipeImageRepository = FakeRecipeImageRepository(),
    downloader: ImageDownloader = FakeImageDownloader(),
    shrinker: ImageShrinker = FakeImageShrinker(),
    photos: LocalPhotos = FakeLocalPhotos(),
    cache: RecipeListCache = RecipeListCache(InMemorySessionStore(parentSession)),
) = RecipeImageUseCases(
    PrepareRecipeImageUseCase(downloader, shrinker, photos),
    SetRecipeImageUseCase(repository, cache),
    DeleteRecipeImageUseCase(repository, cache),
)
