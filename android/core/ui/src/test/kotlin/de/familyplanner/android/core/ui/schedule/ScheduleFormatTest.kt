package de.familyplanner.android.core.ui.schedule

import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals

class ScheduleFormatTest {
    private val saturday = LocalDate.of(2026, 12, 19)
    private val sunday = saturday.plusDays(1)
    private val two = LocalTime.of(14, 0)
    private val four = LocalTime.of(16, 0)

    @Test
    fun `day header and weekday are german`() {
        assertEquals("Sa. 19.12.", formatDayHeader(saturday))
        assertEquals("Sa.", formatShortWeekday(saturday))
    }

    @Test
    fun `time line shows a time, a range or all day`() {
        assertEquals("ganztägig", formatScheduleTime(Schedule(saturday, null, null, null)))
        assertEquals("14:00", formatScheduleTime(Schedule(saturday, two, null, null)))
        assertEquals("14:00–16:00", formatScheduleTime(Schedule(saturday, two, null, four)))
        assertEquals("14:00", formatScheduleTime(Schedule(saturday, two, sunday, four)))
    }

    @Test
    fun `full line for single and several days`() {
        assertEquals("Sa. 19.12.", formatSchedule(Schedule(saturday, null, null, null)))
        assertEquals("Sa. 19.12. 14:00", formatSchedule(Schedule(saturday, two, null, null)))
        assertEquals("Sa. 19.12. 14:00–16:00", formatSchedule(Schedule(saturday, two, null, four)))
        assertEquals("Sa. 19.12.–So. 20.12.", formatSchedule(Schedule(saturday, null, sunday, null)))
        assertEquals("Sa. 19.12. 14:00 – So. 20.12. 16:00", formatSchedule(Schedule(saturday, two, sunday, four)))
        assertEquals("Sa. 19.12. 14:00 – So. 20.12.", formatSchedule(Schedule(saturday, two, sunday, null)))
    }
}
