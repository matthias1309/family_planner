package de.familyplanner.core.time

import de.familyplanner.core.error.AppException
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DateParsingTest {
    @Test
    fun `parseDate reads an ISO date`() {
        assertEquals(LocalDate.of(2026, 12, 14), parseDate("2026-12-14", "from"))
    }

    @Test
    fun `parseDate rejects dates that do not exist or are out of range`() {
        listOf("2026-02-30", "14.12.2026", "1999-12-31", "2101-01-01", "").forEach {
            assertFailsWith<AppException.Validation>(it) { parseDate(it, "from") }
        }
    }

    @Test
    fun `parseTime accepts exactly HH mm`() {
        assertEquals(LocalTime.of(9, 0), parseTime("09:00", "startTime"))
        listOf("9:00", "09:00:00", "24:00", "").forEach {
            assertFailsWith<AppException.Validation>(it) { parseTime(it, "startTime") }
        }
    }

    @Test
    fun `formatTime pads with zeros`() {
        assertEquals("07:05", formatTime(LocalTime.of(7, 5)))
    }
}
