package de.familyplanner.android.feature.meals.data.recipe

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import de.familyplanner.android.feature.meals.domain.recipe.ImageSource
import de.familyplanner.android.feature.meals.domain.recipe.LocalPhotos
import java.io.File

private const val TAG = "LocalPhotos"
private const val CAMERA_DIR = "camera"

/** Wie im Manifest: `${applicationId}.recipeimages`. */
private fun cameraAuthority(context: Context) = "${context.packageName}.recipeimages"

/** Neue leere Datei im Cache, in die die Kamera-App schreiben darf. */
fun createCameraUri(context: Context): Uri {
    val directory = File(context.cacheDir, CAMERA_DIR).apply { mkdirs() }
    return FileProvider.getUriForFile(context, cameraAuthority(context), File.createTempFile("recipe", ".jpg", directory))
}

class AndroidLocalPhotos(
    private val context: Context,
) : LocalPhotos {
    override fun source(uri: String) = ImageSource { context.contentResolver.openInputStream(Uri.parse(uri)) }

    override fun discard(uri: String) {
        val parsed = Uri.parse(uri)
        // Nur eigene Aufnahmen: Ein Foto aus der Galerie darf nie gelöscht werden.
        if (parsed.authority != cameraAuthority(context)) return
        try {
            context.contentResolver.delete(parsed, null, null)
        } catch (e: IllegalArgumentException) {
            // Liegt im Cache und wird notfalls vom System aufgeräumt.
            Log.w(TAG, "Camera file not deleted", e)
        }
    }
}
