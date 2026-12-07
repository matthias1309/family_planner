package de.familyplanner.android.feature.meals.domain.recipe

import de.familyplanner.android.core.data.ApiResult
import java.io.InputStream

/** Grenzen für Rezeptbilder (ADR-0020); der Server nimmt höchstens [UPLOAD_BYTES_MAX] als JPEG an. */
object RecipeImageLimits {
    const val EDGE_MAX_PX = 1024
    const val UPLOAD_BYTES_MAX = 1_048_576
    const val DOWNLOAD_BYTES_MAX = 10L * 1024 * 1024

    /** Über jedem Handyfoto (200 Megapixel); schützt vor Bildern, die beim Dekodieren den Speicher sprengen. */
    const val SOURCE_PIXELS_MAX = 220_000_000L
}

/** Mehrfach lesbare Bildquelle; `null` oder eine Exception = nicht (mehr) lesbar. */
fun interface ImageSource {
    fun open(): InputStream?
}

/** Lädt ein fremdes Bild; `null` = nicht ladbar (kein Netz, kein Bild, zu groß). Nie mit Token (ADR-0020). */
interface ImageDownloader {
    suspend fun download(url: String): ByteArray?
}

/** Dreht nach EXIF, verkleinert auf JPEG innerhalb von [RecipeImageLimits], ohne Metadaten; `null` = nicht dekodierbar. */
interface ImageShrinker {
    suspend fun shrink(source: ImageSource): ByteArray?
}

/** Aufgenommene oder gewählte Fotos, adressiert über ihre URI. */
interface LocalPhotos {
    fun source(uri: String): ImageSource

    /** Löscht die Datei einer Aufnahme dieser App; fremde Fotos (Galerie) bleiben unberührt. */
    fun discard(uri: String)
}

interface RecipeImageRepository {
    /** [jpeg] innerhalb von [RecipeImageLimits]; Antwort ist die neue `imageId`. */
    suspend fun upload(
        recipeId: String,
        jpeg: ByteArray,
    ): ApiResult<String>

    suspend fun delete(recipeId: String): ApiResult<Unit>
}

/** Seitenbild oder Foto → hochladbares JPEG. */
class PrepareRecipeImageUseCase(
    private val downloader: ImageDownloader,
    private val shrinker: ImageShrinker,
    private val photos: LocalPhotos,
) {
    suspend fun fromUrl(url: String): ByteArray? {
        val original = downloader.download(url) ?: return null
        return shrinker.shrink { original.inputStream() }
    }

    suspend fun fromPhoto(uri: String): ByteArray? =
        try {
            shrinker.shrink(photos.source(uri))
        } finally {
            photos.discard(uri)
        }
}

class SetRecipeImageUseCase(
    private val repository: RecipeImageRepository,
    private val cache: RecipeListCache,
) {
    suspend operator fun invoke(
        recipeId: String,
        jpeg: ByteArray,
    ): ApiResult<String> =
        repository.upload(recipeId, jpeg).also { result ->
            if (result is ApiResult.Success) cache.setImage(recipeId, result.data)
        }
}

class DeleteRecipeImageUseCase(
    private val repository: RecipeImageRepository,
    private val cache: RecipeListCache,
) {
    suspend operator fun invoke(recipeId: String): ApiResult<Unit> =
        repository.delete(recipeId).also { result ->
            if (result is ApiResult.Success) cache.setImage(recipeId, null)
        }
}

class RecipeImageUseCases(
    val prepare: PrepareRecipeImageUseCase,
    val set: SetRecipeImageUseCase,
    val delete: DeleteRecipeImageUseCase,
)

private fun RecipeListCache.setImage(
    recipeId: String,
    imageId: String?,
) = update { recipes -> recipes.map { if (it.id == recipeId) it.copy(imageId = imageId) else it } }
