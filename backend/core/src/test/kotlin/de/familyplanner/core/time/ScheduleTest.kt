package de.familyplanner.core.time

import de.familyplanner.core.error.AppException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScheduleTest {
    private fun day(value: String) = LocalDate.parse(value)

    private fun rejected(
        start: String,
        startTime: String? = null,
        end: String? = null,
        endTime: String? = null,
    ) = assertFailsWith<AppException.Validation> { schedule(start, startTime, end, endTime) }

    @Test
    fun `REQ-LEIS-010 without start time the entry lasts all day`() {
        val schedule = schedule("2026-12-19", null, null, null)

        assertEquals(Schedule(day("2026-12-19"), null, null, null), schedule)
        assertEquals(day("2026-12-19"), schedule.lastDate)
    }

    @Test
    fun `REQ-LEIS-010 empty times count as not given`() {
        assertEquals(Schedule(day("2026-12-19"), null, null, null), schedule("2026-12-19", "", null, ""))
    }

    @Test
    fun `REQ-LEIS-010 end date equal to start date is stored as null`() {
        assertNull(schedule("2026-12-19", null, "2026-12-19", null).endDate)
    }

    @Test
    fun `REQ-LEIS-010 end date before start date is rejected`() {
        rejected("2026-12-19", end = "2026-12-18")
    }

    @Test
    fun `REQ-LEIS-010 end time needs a start time`() {
        rejected("2026-12-19", endTime = "15:00")
    }

    @Test
    fun `REQ-LEIS-010 end time on the same day must be after the start time`() {
        rejected("2026-12-19", "14:00", endTime = "14:00")
        rejected("2026-12-19", "14:00", endTime = "13:59")
        assertEquals(LocalTime.of(14, 1), schedule("2026-12-19", "14:00", null, "14:01").endTime)
    }

    @Test
    fun `REQ-LEIS-010 an entry over several days may end earlier in the day than it starts`() {
        val schedule = schedule("2026-12-19", "10:00", "2026-12-20", "09:00")

        assertEquals(day("2026-12-20"), schedule.lastDate)
        assertEquals(LocalTime.of(9, 0), schedule.endTime)
    }

    @Test
    fun `REQ-CAL-001 an entry touches a range that contains one of its days`() {
        val newYear = schedule("2026-12-31", null, "2027-01-01", null)

        assertTrue(newYear.touches(day("2027-01-01"), day("2027-01-31")))
        assertTrue(newYear.touches(day("2026-12-01"), day("2026-12-31")))
        assertFalse(newYear.touches(day("2027-01-02"), day("2027-01-31")))
        assertFalse(newYear.touches(day("2026-12-01"), day("2026-12-30")))
    }

    @Test
    fun `REQ-LEIS-011 an entry is upcoming until its last day is over`() {
        val weekend = schedule("2026-12-19", null, "2026-12-20", null)

        assertTrue(weekend.isUpcoming(day("2026-12-20")))
        assertFalse(weekend.isUpcoming(day("2026-12-21")))
    }

    @Test
    fun `REQ-CAL-001 all day entries come before timed entries of the same day`() {
        val nine = schedule("2026-12-19", "09:00", null, null)
        val allDay = schedule("2026-12-19", null, null, null)
        val dayBefore = schedule("2026-12-18", "23:00", null, null)

        assertEquals(listOf(dayBefore, allDay, nine), listOf(nine, allDay, dayBefore).sortedWith(SCHEDULE_ORDER))
    }

    @Test
    fun `REQ-LEIS-011 today is the date in Berlin`() {
        val clock = Clock.fixed(Instant.parse("2026-03-28T23:30:00Z"), ZoneOffset.UTC)

        assertEquals(day("2026-03-29"), today(clock))
    }
}
