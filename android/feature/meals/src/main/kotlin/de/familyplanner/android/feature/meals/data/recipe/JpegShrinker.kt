package de.familyplanner.android.feature.meals.data.recipe

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import de.familyplanner.android.feature.meals.domain.recipe.ImageShrinker
import de.familyplanner.android.feature.meals.domain.recipe.ImageSource
import de.familyplanner.android.feature.meals.domain.recipe.RecipeImageLimits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "ImageShrink"

/** Erst gute Qualität, nur bei mehr als 1 MB stärker komprimieren. */
private val JPEG_QUALITIES = listOf(80, 70, 60)
private const val HALF_TURN = 180

/** Neu kodiert, damit keine Metadaten (z. B. Aufnahmeort) das Gerät verlassen (ADR-0020). */
class JpegShrinker(
    private val sourcePixelsMax: Long = RecipeImageLimits.SOURCE_PIXELS_MAX,
) : ImageShrinker {
    // Fremde Content-Provider werfen auch Laufzeitfehler (z. B. erloschene Freigabe): melden statt abstürzen.
    // Im Block wird nicht suspendiert, ein Abbruch kann also nicht verschluckt werden.
    @Suppress("TooGenericExceptionCaught")
    override suspend fun shrink(source: ImageSource): ByteArray? =
        // IO: Ein Foto aus der Cloud-Galerie wird beim Lesen erst heruntergeladen.
        withContext(Dispatchers.IO) {
            try {
                decodeSampled(source)?.let { encode(oriented(it, source)) }
            } catch (e: IOException) {
                unreadable(e)
            } catch (e: RuntimeException) {
                unreadable(e)
            }
        }

    private fun unreadable(cause: Exception): ByteArray? {
        Log.w(TAG, "Image not readable", cause)
        return null
    }

    private fun <T> ImageSource.read(block: (InputStream) -> T): T? = open()?.use(block)

    /** Nie das volle Bild dekodieren: Unterabtastung verhindert Speichermangel bei großen Fotos. */
    private fun decodeSampled(source: ImageSource): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        source.read { BitmapFactory.decodeStream(it, null, bounds) }
        val longEdge = max(bounds.outWidth, bounds.outHeight)
        if (longEdge <= 0 || bounds.outWidth.toLong() * bounds.outHeight > sourcePixelsMax) return null
        var sample = 1
        while (longEdge / (sample * 2) >= RecipeImageLimits.EDGE_MAX_PX) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return source.read { BitmapFactory.decodeStream(it, null, options) }
    }

    /** Skaliert, dreht/spiegelt nach EXIF und legt Transparenz auf Weiß (JPEG kennt keine). */
    private fun oriented(
        bitmap: Bitmap,
        source: ImageSource,
    ): Bitmap {
        val exif = source.read { ExifInterface(it) }
        val longEdge = max(bitmap.width, bitmap.height)
        val scale = (RecipeImageLimits.EDGE_MAX_PX.toFloat() / longEdge).coerceAtMost(1f)
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val degrees = exif?.rotationDegrees ?: 0
        val sideways = degrees % HALF_TURN != 0
        val target = Bitmap.createBitmap(if (sideways) height else width, if (sideways) width else height, Bitmap.Config.ARGB_8888)
        val matrix =
            Matrix().apply {
                setScale(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
                postTranslate(-width / 2f, -height / 2f)
                if (exif?.isFlipped == true) postScale(-1f, 1f)
                postRotate(degrees.toFloat())
                postTranslate(target.width / 2f, target.height / 2f)
            }
        Canvas(target).apply {
            drawColor(Color.WHITE)
            drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        bitmap.recycle()
        return target
    }

    private fun encode(bitmap: Bitmap): ByteArray? =
        try {
            JPEG_QUALITIES.firstNotNullOfOrNull { quality ->
                val out = ByteArrayOutputStream()
                val written = bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                out.toByteArray().takeIf { written && it.size <= RecipeImageLimits.UPLOAD_BYTES_MAX }
            }
        } finally {
            bitmap.recycle()
        }
}
