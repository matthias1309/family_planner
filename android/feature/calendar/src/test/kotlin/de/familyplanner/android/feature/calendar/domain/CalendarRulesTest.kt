package de.familyplanner.android.feature.calendar.domain

import de.familyplanner.android.feature.calendar.fakes.entry
import de.familyplanner.android.feature.calendar.fakes.today
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CalendarRulesTest {
    private val tomorrow = today.plusDays(1)

    @Test
    fun `REQ-CAL-001 lists upcoming entries grouped by day, all-day first`() {
        val timed = entry("t", day = tomorrow, time = LocalTime.of(14, 0))
        val allDay = entry("a", day = tomorrow)
        val past = entry("x", day = today.minusDays(1))
        val later = entry("l", day = today.plusDays(9))

        val groups = groupByStartDay(listOf(later, timed, past, allDay), today)

        assertEquals(listOf(tomorrow to listOf(allDay, timed), today.plusDays(9) to listOf(later)), groups)
    }

    @Test
    fun `REQ-CAL-001 a running multi-day entry is listed under today`() {
        val holiday = entry("h", day = today.minusDays(3), endDate = today.plusDays(2))

        assertEquals(listOf(today to listOf(holiday)), groupByStartDay(listOf(holiday), today))
    }

    @Test
    fun `REQ-CAL-001 marks every day of a multi-day entry in both months`() {
        val entries = listOf(entry("m", day = LocalDate.of(2026, 12, 30), endDate = LocalDate.of(2027, 1, 2)))

        assertEquals(setOf(30, 31), entryCounts(entries, YearMonth.of(2026, 12)).keys.map { it.dayOfMonth }.toSet())
        assertEquals(setOf(1, 2), entryCounts(entries, YearMonth.of(2027, 1)).keys.map { it.dayOfMonth }.toSet())
        assertEquals(entries, entriesOn(entries, LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun `REQ-CAL-005 shows only my next entry within seven days`() {
        val last = entry("last", day = today.plusDays(6))
        val tooLate = entry("late", day = today.plusDays(7))
        val foreign = entry("foreign", day = tomorrow, participantIds = listOf("p-1"))

        assertEquals(last, nextForMember(listOf(tooLate, foreign, last), "c-1", today))
        assertNull(nextForMember(listOf(tooLate, foreign), "c-1", today))
    }

    @Test
    fun `REQ-CAL-005 a running entry counts`() {
        val running = entry("r", day = today.minusDays(1), endDate = today)

        assertEquals(running, nextForMember(listOf(entry("n"), running), "c-1", today))
    }

    @Test
    fun `the window starts with the month and stays within the server limit`() {
        val window = calendarWindow(LocalDate.of(2027, 12, 15))

        assertEquals(LocalDate.of(2027, 12, 1), window.from)
        assertEquals(LocalDate.of(2028, 11, 30), window.to)
        assertTrue(ChronoUnit.DAYS.between(window.from, window.to) < 366)
    }

    @Test
    fun `past months cannot be shown`() {
        val old = calendarWindow(today.minusMonths(1))

        val shown = months(old, today)

        assertEquals(YearMonth.of(2026, 12), shown.first())
        assertEquals(YearMonth.of(2027, 10), shown.last())
        assertEquals(12, months(calendarWindow(today), today).size)
    }
}
