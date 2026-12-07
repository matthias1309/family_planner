package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException
import de.familyplanner.meals.fakes.jpeg
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RecipeImageRulesTest {
    private fun rejection(bytes: ByteArray) = assertFailsWith<AppException.Validation> { validatedJpeg(bytes) }.message

    @Test
    fun `REQ-MEAL-077 empty image is rejected`() {
        assertEquals("Bild fehlt", rejection(ByteArray(0)))
    }

    @Test
    fun `REQ-MEAL-077 image above one megabyte is rejected`() {
        assertEquals("Bild ist größer als 1 MB", rejection(jpeg(RECIPE_IMAGE_BYTES_MAX + 1)))
    }

    @Test
    fun `REQ-MEAL-077 png and truncated signature are rejected`() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A)

        assertEquals("Nur JPEG-Bilder", rejection(png))
        assertEquals("Nur JPEG-Bilder", rejection(byteArrayOf(0xFF.toByte(), 0xD8.toByte())))
    }

    @Test
    fun `REQ-MEAL-077 jpeg of exactly one megabyte is accepted unchanged`() {
        val bytes = jpeg(RECIPE_IMAGE_BYTES_MAX)

        assertContentEquals(bytes, validatedJpeg(bytes))
    }
}
