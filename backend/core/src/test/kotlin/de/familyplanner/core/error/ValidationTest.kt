package de.familyplanner.core.error

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

private const val MAX = 500
private const val MESSAGE = "Ungültig"

class ValidationTest {
    private fun check(value: String?) = validatedHttpUrl(value, MAX, MESSAGE)

    @Test
    fun `blank url becomes null`() {
        assertNull(check(null))
        assertNull(check("   "))
    }

    @Test
    fun `http and https urls with host are trimmed and kept`() {
        assertEquals("https://example.org/a", check("  https://example.org/a "))
        assertEquals("HTTP://example.org", check("HTTP://example.org"))
    }

    @Test
    fun `other schemes, missing host, garbage and too long urls are rejected`() {
        val tooLong = "https://example.org/" + "a".repeat(MAX)
        listOf("ftp://example.org", "https://", "example.org", "https://exa mple.org", tooLong).forEach {
            assertEquals(MESSAGE, assertFailsWith<AppException.Validation>(it) { check(it) }.message)
        }
    }
}
