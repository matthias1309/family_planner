package de.familyplanner.android.feature.meals.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import de.familyplanner.android.feature.meals.data.recipe.JpegShrinker
import de.familyplanner.android.feature.meals.domain.recipe.ImageSource
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImageLimits
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Native Grafik: sonst dekodiert und kodiert Robolectric keine echten Bilder.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JpegShrinkerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val shrinker = JpegShrinker()

    private fun encode(
        bitmap: Bitmap,
        format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG,
    ) = ByteArrayOutputStream().also { bitmap.compress(format, 100, it) }.toByteArray()

    private fun image(
        width: Int,
        height: Int,
        color: Int = Color.RED,
    ) = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    private fun shrink(bytes: ByteArray) = runBlocking { shrinker.shrink(ImageSource { bytes.inputStream() }) }

    private fun decode(bytes: ByteArray) = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

    private fun withExif(change: ExifInterface.() -> Unit): ByteArray {
        val file = folder.newFile("photo.jpg")
        file.writeBytes(encode(image(40, 20), Bitmap.CompressFormat.JPEG))
        ExifInterface(file).apply(change).saveAttributes()
        return file.readBytes()
    }

    @Test
    fun `REQ-MEAL-077 large image becomes a jpeg with at most 1024 px and 1 MB`() {
        val result = assertNotNull(shrink(encode(image(3000, 2000))))

        assertEquals(listOf(0xFF, 0xD8, 0xFF), result.take(3).map { it.toInt() and 0xFF })
        assertEquals(1024, decode(result).width)
        assertEquals(683, decode(result).height)
        assertTrue(result.size <= RecipeImageLimits.UPLOAD_BYTES_MAX)
    }

    @Test
    fun `REQ-MEAL-077 small image keeps its size`() {
        val result = decode(assertNotNull(shrink(encode(image(300, 200)))))

        assertEquals(300 to 200, result.width to result.height)
    }

    @Test
    fun `REQ-MEAL-077 hardly compressible image still fits into the upload limit`() {
        val random = Random(1)
        val pixels = IntArray(1024 * 1024) { random.nextInt() or Color.BLACK }
        val noise = Bitmap.createBitmap(pixels, 1024, 1024, Bitmap.Config.ARGB_8888)

        // Entweder verlustreicher kodiert oder verworfen – nie zu groß hochgeladen.
        val result = shrink(encode(noise))

        assertTrue(result == null || result.size <= RecipeImageLimits.UPLOAD_BYTES_MAX)
    }

    @Test
    fun `REQ-MEAL-077 transparent areas become white`() {
        val result = decode(assertNotNull(shrink(encode(image(10, 10, Color.TRANSPARENT)))))

        assertTrue(Color.red(result.getPixel(5, 5)) > 240 && Color.blue(result.getPixel(5, 5)) > 240)
    }

    @Test
    fun `REQ-MEAL-077 broken or unreadable data gives nothing`() {
        assertNull(shrink("kein Bild".toByteArray()))
        assertNull(shrink(ByteArray(0)))
        assertNull(runBlocking { shrinker.shrink(ImageSource { null }) })
        assertNull(runBlocking { shrinker.shrink(ImageSource { throw IOException("weg") }) })
        assertNull(runBlocking { shrinker.shrink(ImageSource { throw SecurityException("keine Freigabe") }) })
    }

    @Test
    fun `REQ-MEAL-077 an image with too many pixels is not decoded`() {
        val strict = JpegShrinker(sourcePixelsMax = 99)
        val bytes = encode(image(10, 10))

        assertNull(runBlocking { strict.shrink(ImageSource { bytes.inputStream() }) })
    }

    @Test
    fun `REQ-MEAL-076 camera orientation is applied`() {
        val rotated = withExif { setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString()) }

        val result = decode(assertNotNull(shrink(rotated)))

        assertEquals(20 to 40, result.width to result.height)
    }

    @Test
    fun `REQ-MEAL-076 location data is removed`() {
        val tagged = withExif { setLatLong(50.1, 8.6) }
        assertNotNull(ExifInterface(tagged.inputStream()).latLong)

        val result = assertNotNull(shrink(tagged))

        assertNull(ExifInterface(result.inputStream()).latLong)
    }
}
