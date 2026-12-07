package de.familyplanner.android.feature.meals.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import de.familyplanner.android.feature.meals.data.recipe.AndroidLocalPhotos
import de.familyplanner.android.feature.meals.data.recipe.createCameraUri
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class AndroidLocalPhotosTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val photos = AndroidLocalPhotos(context)

    private fun cameraFiles() = File(context.cacheDir, "camera").listFiles().orEmpty().toList()

    @Test
    fun `REQ-MEAL-076 camera file can be read and is deleted afterwards`() {
        val uri = createCameraUri(context)
        cameraFiles().single().writeText("foto")

        assertEquals("foto", photos.source(uri.toString()).open()?.use { String(it.readBytes()) })
        photos.discard(uri.toString())

        assertTrue(cameraFiles().isEmpty())
    }

    @Test
    fun `REQ-MEAL-076 photos of other apps are never deleted`() {
        val foreign = File(context.cacheDir, "galerie.jpg").apply { writeText("foto") }

        photos.discard(Uri.fromFile(foreign).toString())
        photos.discard("content://media/external/images/1")

        assertTrue(foreign.exists())
    }
}
