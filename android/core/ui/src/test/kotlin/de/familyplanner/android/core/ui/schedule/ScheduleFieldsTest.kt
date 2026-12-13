package de.familyplanner.android.core.ui.schedule

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.familyplanner.android.core.ui.theme.FamilyPlannerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h2000dp")
class ScheduleFieldsTest {
    @get:Rule
    val compose = createComposeRule()

    private val saturday = LocalDate.of(2026, 12, 19)
    private var draft by mutableStateOf(ScheduleDraft(saturday))

    private fun show() =
        compose.setContent {
            FamilyPlannerTheme { ScheduleFields(draft, listOf("p-1" to "Anna", "c-1" to "Ben"), { draft = it }) }
        }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    @Test
    fun `REQ-LEIS-010 the time switch reveals the start time`() {
        show()
        compose.onNodeWithText("Datum: Sa. 19.12.").assertIsDisplayed()

        tap("Uhrzeit")

        compose.onNodeWithText("Beginn: 14:00").assertIsDisplayed()
        tap("Endzeit")
        compose.onNodeWithText("Ende: 16:00").assertIsDisplayed()
        tap("Uhrzeit")
        assertFalse(draft.hasStartTime || draft.hasEndTime)
    }

    @Test
    fun `REQ-LEIS-010 several days defaults to the next day`() {
        show()

        tap("Mehrtägig")

        assertTrue(draft.hasEndDate)
        compose.onNodeWithText("Bis: So. 20.12.").assertIsDisplayed()
    }

    @Test
    fun `REQ-LEIS-010 participants can be toggled and all selected`() {
        show()

        tap("Ben")
        assertEquals(listOf("c-1"), draft.participantIds)
        compose.onNodeWithText("Ben").assertIsSelected()
        tap("Alle")
        assertEquals(listOf("p-1", "c-1"), draft.participantIds)
        tap("Ben")
        assertEquals(listOf("p-1"), draft.participantIds)
    }

    @Test
    fun `picker millis are utc midnight of the date`() {
        assertEquals(saturday, pickerMillisToDate(dateToPickerMillis(saturday)))
    }
}
