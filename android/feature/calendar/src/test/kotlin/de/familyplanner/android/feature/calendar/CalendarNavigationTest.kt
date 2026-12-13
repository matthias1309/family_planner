package de.familyplanner.android.feature.calendar

import de.familyplanner.android.feature.calendar.fakes.entry
import de.familyplanner.android.feature.calendar.fakes.leisureOrigin
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CalendarNavigationTest {
    private val sourced = entry("a", origin = leisureOrigin)

    @Test
    fun `REQ-CAL-002 a source entry leads to its source while connected`() {
        assertEquals(leisureOrigin, sourceToOpen(sourced, isOffline = false))
        assertNull(sourceToOpen(entry("e"), isOffline = false))
    }

    @Test
    fun `REQ-CAL-004 offline the stored entry is shown instead of the source`() {
        assertNull(sourceToOpen(sourced, isOffline = true))
    }
}
