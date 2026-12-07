package de.familyplanner.android.feature.meals.ui.image

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ImageRequest
import okhttp3.OkHttpClient
import org.koin.compose.koinInject

private const val DISK_CACHE_DIR = "recipe_images"
private const val DISK_CACHE_BYTES = 50L * 1024 * 1024

/** Was die Bild-Composables brauchen: Loader und Basis-URL des Pi (endet mit `/`). */
class RecipeImages(
    val loader: ImageLoader,
    val baseUrl: String,
)

/** Ohne Wert (Vorschau, Tests) zeigen alle Bild-Composables den Platzhalter. */
val LocalRecipeImages = staticCompositionLocalOf<RecipeImages?> { null }

@Composable
fun ProvideRecipeImages(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRecipeImages provides koinInject<RecipeImages>(), content = content)
}

/**
 * Loader nur für Bilder vom Pi: [client] trägt Geräte-Token und gepinntes Zertifikat, fremde URLs gehören nicht hierher.
 * Der Disk-Cache (LRU) liegt im Cache-Ordner und damit in keinem Backup (ADR-0020).
 */
fun createRecipeImageLoader(
    context: Context,
    client: OkHttpClient,
): ImageLoader =
    ImageLoader
        .Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { client })) }
        .diskCache {
            DiskCache
                .Builder()
                .directory(context.cacheDir.resolve(DISK_CACHE_DIR))
                .maxSizeBytes(DISK_CACHE_BYTES)
                .build()
        }.build()

/** `?v=` wechselt mit jedem Ersetzen, damit nie ein altes Bild aus einem Cache kommt. */
fun recipeImageUrl(
    baseUrl: String,
    recipeId: String,
    imageId: String,
): String = "${baseUrl}api/v1/meals/recipes/$recipeId/image?v=$imageId"

/**
 * Im Disk-Cache zählt nur die [imageId] (auch offline, REQ-MEAL-080). Der Schlüssel im Arbeitsspeicher bleibt der
 * von Coil (URL und Größe), sonst würde das große Bild aus der kleinen Vorschau hochskaliert.
 */
fun recipeImageRequest(
    context: Context,
    url: String,
    imageId: String,
): ImageRequest =
    ImageRequest
        .Builder(context)
        .data(url)
        .diskCacheKey(imageId)
        .build()
