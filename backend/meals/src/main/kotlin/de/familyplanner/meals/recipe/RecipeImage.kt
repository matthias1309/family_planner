package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException
import java.time.Instant

/** Upper bound of a stored image (ADR-0020). */
const val RECIPE_IMAGE_BYTES_MAX = 1_048_576

const val NOT_A_JPEG = "Nur JPEG-Bilder"
const val IMAGE_TOO_LARGE = "Bild ist größer als 1 MB"

private val JPEG_SIGNATURE = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())

/** New with every upload, so that clients can cache an image forever under this key. */
@JvmInline
value class RecipeImageId(
    val value: String,
)

/** Stored JPEG of a recipe; [content] is never logged. Deliberately no data class because of the byte array. */
class RecipeImage(
    val recipeId: RecipeId,
    val imageId: RecipeImageId,
    val content: ByteArray,
    val updatedAt: Instant,
)

/** Result of an atomic image write. */
enum class RecipeImageOutcome { DONE, RECIPE_NOT_FOUND }

/** Rejects empty, oversized or non-JPEG content; returns the bytes unchanged. The image is not decoded. */
fun validatedJpeg(bytes: ByteArray): ByteArray {
    val error =
        when {
            bytes.isEmpty() -> "Bild fehlt"
            bytes.size > RECIPE_IMAGE_BYTES_MAX -> IMAGE_TOO_LARGE
            !bytes.startsWith(JPEG_SIGNATURE) -> NOT_A_JPEG
            else -> return bytes
        }
    throw AppException.Validation(error)
}

private fun ByteArray.startsWith(prefix: ByteArray): Boolean = size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }
