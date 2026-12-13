package de.familyplanner.android.app

import de.familyplanner.android.feature.calendar.domain.EntryOrigin
import de.familyplanner.android.feature.leisure.IdeaDetailRoute
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CalendarTargetsTest {
    private fun origin(targetType: String) = EntryOrigin("leisure.activity", "a-1", targetType, "i-1")

    @Test
    fun `REQ-CAL-002 a leisure entry leads back to its idea`() {
        assertEquals(IdeaDetailRoute("i-1"), calendarTarget(origin("leisure.idea")))
    }

    @Test
    fun `an unknown source has no target`() {
        assertNull(calendarTarget(origin("school.exam")))
    }
}
