package de.familyplanner.android.core.ui.schedule

import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ScheduleParsingTest {
    @Test
    fun `iso values are read`() {
        assertEquals(
            Schedule(LocalDate.of(2026, 12, 19), LocalTime.of(14, 0), LocalDate.of(2026, 12, 20), null),
            parseSchedule("2026-12-19", "14:00", "2026-12-20", null),
        )
    }

    @Test
    fun `one unreadable value rejects the whole schedule`() {
        assertNull(parseSchedule("19.12.2026", null, null, null))
        assertNull(parseSchedule("2026-12-19", "2 Uhr", null, null))
    }
}
