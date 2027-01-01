package de.familyplanner.android.core.data

import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ParsingTest {
    @Test
    fun `instants are parsed, missing or unreadable ones are null`() {
        assertEquals(Instant.ofEpochSecond(0), parseInstant("1970-01-01T00:00:00Z"))
        assertNull(parseInstant(null))
        assertNull(parseInstant("gestern"))
    }

    @Test
    fun `dates are parsed, missing or unreadable ones are null`() {
        assertEquals(LocalDate.of(2026, 12, 19), parseDate("2026-12-19"))
        assertNull(parseDate(null))
        assertNull(parseDate("2026-02-30"))
    }

    @Test
    fun `mapAllOrNull keeps the order and gives up on the first unmapped element`() {
        assertEquals(listOf(1, 2), listOf("1", "2").mapAllOrNull { it.toIntOrNull() })
        assertEquals(emptyList(), emptyList<String>().mapAllOrNull { it.toIntOrNull() })
        assertNull(listOf("1", "x", "3").mapAllOrNull { it.toIntOrNull() })
    }
}
