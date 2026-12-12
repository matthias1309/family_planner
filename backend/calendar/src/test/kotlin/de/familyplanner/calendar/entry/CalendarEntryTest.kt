package de.familyplanner.calendar.entry

import de.familyplanner.core.error.AppException
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.time.schedule
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CalendarEntryTest {
    private val input = CalendarEntryInput("  Oma kommt ", "", "  ", "2026-12-18", null, null, null, listOf("m1"))
    private val who = listOf(MemberId("m1"))

    private fun day(value: String) = LocalDate.parse(value)

    @Test
    fun `REQ-CAL-002 input is trimmed and gets the default symbol`() {
        val content = validated(input, schedule("2026-12-18", null, null, null), who)

        assertEquals("Oma kommt", content.title)
        assertEquals("📅", content.emoji)
        assertNull(content.note)
    }

    @Test
    fun `REQ-CAL-002 missing or too long title, symbol and note are rejected`() {
        val day = schedule("2026-12-18", null, null, null)

        listOf(
            input.copy(title = " "),
            input.copy(title = "x".repeat(ENTRY_TITLE_MAX + 1)),
            input.copy(emoji = "x".repeat(ENTRY_EMOJI_MAX + 1)),
            input.copy(note = "x".repeat(ENTRY_NOTE_MAX + 1)),
        ).forEach {
            assertFailsWith<AppException.Validation>(it.toString()) { validated(it, day, who) }
        }
    }

    @Test
    fun `REQ-CAL-001 a range covers at most 366 days`() {
        requireRange(day("2028-01-01"), day("2028-12-31"))
        requireRange(day("2026-12-14"), day("2026-12-14"))

        assertFailsWith<AppException.Validation> { requireRange(day("2028-01-01"), day("2029-01-01")) }
        assertFailsWith<AppException.Validation> { requireRange(day("2026-12-14"), day("2026-12-13")) }
    }

    @Test
    fun `REQ-CAL-001 entries are sorted by start, all day first, then by title`() {
        fun entry(
            id: String,
            title: String,
            date: String,
            time: String? = null,
        ) = CalendarEntry(
            CalendarEntryId(id),
            title,
            "📅",
            null,
            schedule(date, time, null, null),
            who,
            null,
            Instant.EPOCH,
            Instant.EPOCH,
        )
        val nextMonth = entry("1", "A", "2027-01-01")
        val nine = entry("2", "A", "2026-12-31", "09:00")
        val zebra = entry("3", "Zebra", "2026-12-31")
        val ant = entry("4", "Ameise", "2026-12-31")

        assertEquals(listOf(ant, zebra, nine, nextMonth), listOf(nextMonth, nine, zebra, ant).byStart())
    }
}
