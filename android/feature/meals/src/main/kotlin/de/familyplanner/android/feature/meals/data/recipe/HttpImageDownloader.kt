package de.familyplanner.android.feature.meals.data.recipe

import android.util.Log
import de.familyplanner.android.feature.meals.domain.recipe.ImageDownloader
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImageLimits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

private const val TAG = "ImageDownload"

/** [client] muss der Client ohne Token sein (`createExternalHttpClient`, ADR-0020). */
class HttpImageDownloader(
    private val client: OkHttpClient,
) : ImageDownloader {
    override suspend fun download(url: String): ByteArray? {
        val target = url.toHttpUrlOrNull() ?: return null
        return runInterruptible(Dispatchers.IO) {
            try {
                client.newCall(Request.Builder().url(target).build()).execute().use { it.imageBytes() }
            } catch (e: IOException) {
                Log.w(TAG, "Image not loadable", e)
                null
            }
        }
    }

    /** `null`, wenn die Antwort kein Bild oder größer als die Grenze ist; gelesen wird höchstens bis zur Grenze. */
    private fun Response.imageBytes(): ByteArray? {
        val isImage = isSuccessful && body.contentType()?.type == "image"
        if (!isImage || body.contentLength() > RecipeImageLimits.DOWNLOAD_BYTES_MAX) return null
        val source = body.source()
        return if (source.request(RecipeImageLimits.DOWNLOAD_BYTES_MAX + 1)) null else source.buffer.readByteArray()
    }
}
