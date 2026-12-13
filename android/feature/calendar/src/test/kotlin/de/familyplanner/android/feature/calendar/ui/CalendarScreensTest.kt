package de.familyplanner.android.feature.calendar.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.core.ui.theme.FamilyPlannerTheme
import de.familyplanner.android.feature.calendar.domain.CalendarEntry
import de.familyplanner.android.feature.calendar.domain.EntryDetail
import de.familyplanner.android.feature.calendar.domain.EntryDraft
import de.familyplanner.android.feature.calendar.fakes.entry
import de.familyplanner.android.feature.calendar.fakes.family
import de.familyplanner.android.feature.calendar.fakes.leisureOrigin
import de.familyplanner.android.feature.calendar.fakes.snapshot
import de.familyplanner.android.feature.calendar.fakes.today
import de.familyplanner.android.feature.calendar.ui.edit.EntryEditEvent
import de.familyplanner.android.feature.calendar.ui.edit.EntryEditScreen
import de.familyplanner.android.feature.calendar.ui.edit.EntryEditUiState
import de.familyplanner.android.feature.calendar.ui.entry.EntryDetailEvent
import de.familyplanner.android.feature.calendar.ui.entry.EntryDetailScreen
import de.familyplanner.android.feature.calendar.ui.entry.EntryDetailUiState
import de.familyplanner.android.feature.calendar.ui.list.CalendarEvent
import de.familyplanner.android.feature.calendar.ui.list.CalendarMode
import de.familyplanner.android.feature.calendar.ui.list.CalendarScreen
import de.familyplanner.android.feature.calendar.ui.list.CalendarUiState
import de.familyplanner.android.feature.calendar.ui.today.TodayNextCard
import de.familyplanner.android.feature.calendar.ui.today.TodayNextUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalTime
import java.time.YearMonth
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h2000dp")
class CalendarScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val climbing =
        entry("a", title = "Kletterhalle", day = today.plusDays(7), time = LocalTime.of(14, 0), origin = leisureOrigin)
    private val trip = entry("t", title = "Ausflug", day = today.plusDays(8), endDate = today.plusDays(9), participantIds = listOf("c-1"))
    private val events = mutableListOf<CalendarEvent>()
    private val opened = mutableListOf<CalendarEntry>()

    private fun state(
        mode: CalendarMode = CalendarMode.LIST,
        isParent: Boolean = true,
        isOffline: Boolean = false,
    ) = CalendarUiState(
        today = today,
        selectedDay = today.plusDays(7),
        snapshot = snapshot(climbing, trip),
        isParent = isParent,
        mode = mode,
        isLoading = false,
        isOffline = isOffline,
    )

    private fun show(state: CalendarUiState) =
        compose.setContent { FamilyPlannerTheme { CalendarScreen(state, { events += it }, { opened += it }, {}) } }

    private fun text(value: String) = compose.onNodeWithText(value)

    @Test
    fun `REQ-CAL-001 list shows date, time or all day, title and participants`() {
        show(state())

        text("Sa. 19.12.").assertIsDisplayed()
        text("👵 Kletterhalle").assertIsDisplayed()
        text("14:00").assertIsDisplayed()
        text("Alle").assertIsDisplayed()
        text("ganztägig · bis Mo. 21.12.").assertIsDisplayed()
        text("Ben").assertIsDisplayed()
        text("👵 Kletterhalle").performClick()

        assertEquals(listOf(climbing), opened)
    }

    @Test
    fun `REQ-CAL-001 month marks days and tapping a day shows its entries`() {
        show(state(CalendarMode.MONTH))

        text("Dezember 2026").assertIsDisplayed()
        compose.onNodeWithContentDescription("19. Dezember, 1 Termin").assertIsDisplayed()
        compose.onNodeWithContentDescription("21. Dezember, 1 Termin").performClick()
        compose.onNodeWithContentDescription("Nächster Monat").performClick()
        text("👵 Kletterhalle").assertIsDisplayed()

        assertEquals(
            listOf(CalendarEvent.SelectDay(today.plusDays(9)), CalendarEvent.ShowMonth(YearMonth.of(2027, 1))),
            events,
        )
    }

    @Test
    fun `REQ-CAL-001 an empty calendar says so`() {
        show(state().copy(snapshot = snapshot()))

        text("Keine Termine in den nächsten Monaten").assertIsDisplayed()
    }

    @Test
    fun `REQ-CAL-002 child sees no add button`() {
        show(state(isParent = false))

        compose.onAllNodesWithText("Termin eintragen").assertCountEquals(0)
    }

    @Test
    fun `REQ-CAL-004 offline shows the time of the stored calendar`() {
        show(state(isOffline = true))

        text("Offline – Stand vom 12.12. 13:00").assertIsDisplayed()
        compose.onAllNodesWithText("Termin eintragen").assertCountEquals(0)
    }

    @Test
    fun `REQ-CAL-002 detail offers changes only when allowed`() {
        val detailEvents = mutableListOf<EntryDetailEvent>()
        val state = EntryDetailUiState(EntryDetail(entry("e", note = "Kuchen"), family), isParent = true, isLoading = false)
        compose.setContent { FamilyPlannerTheme { EntryDetailScreen(state, { detailEvents += it }, {}, {}) } }

        text("👵 Oma kommt").assertIsDisplayed()
        text("So. 13.12.").assertIsDisplayed()
        text("Kuchen").assertIsDisplayed()
        text("Ändern").assertIsDisplayed()
        text("Löschen").performClick()

        assertEquals(listOf<EntryDetailEvent>(EntryDetailEvent.AskDelete), detailEvents)
    }

    @Test
    fun `REQ-CAL-002 a source entry is read only`() {
        val state = EntryDetailUiState(EntryDetail(climbing, family), isParent = true, isLoading = false)
        compose.setContent { FamilyPlannerTheme { EntryDetailScreen(state, {}, {}, {}) } }

        text("Dieser Termin wird an seiner Quelle geändert.").assertIsDisplayed()
        compose.onAllNodesWithText("Ändern").assertCountEquals(0)
    }

    @Test
    fun `a vanished entry is reported`() {
        val state = EntryDetailUiState(isParent = true, isLoading = false, error = AppError.NotFound)
        compose.setContent { FamilyPlannerTheme { EntryDetailScreen(state, {}, {}, {}) } }

        text("Termin nicht mehr vorhanden").assertIsDisplayed()
        text("Erneut versuchen").assertIsDisplayed()
    }

    @Test
    fun `REQ-CAL-002 the form reports input`() {
        val editEvents = mutableListOf<EntryEditEvent>()
        val draft = EntryDraft(title = "Oma", schedule = ScheduleDraft(today, participantIds = listOf("p-1")))
        val state = EntryEditUiState(draft, family, isLoading = false)
        compose.setContent { FamilyPlannerTheme { EntryEditScreen(state, { editEvents += it }, {}) } }

        text("Titel").performTextInput("!")
        text("Speichern").performScrollTo().performClick()

        assertEquals(EntryEditEvent.Save, editEvents.last())
        assertEquals(2, editEvents.size)
    }

    @Test
    fun `REQ-CAL-005 card shows the next entry`() {
        compose.setContent { FamilyPlannerTheme { TodayNextCard(TodayNextUiState(today, climbing), {}) } }

        text("Als Nächstes").assertIsDisplayed()
        text("Sa. 👵 Kletterhalle · 14:00").assertIsDisplayed()
    }

    @Test
    fun `REQ-CAL-005 card names today`() {
        compose.setContent { FamilyPlannerTheme { TodayNextCard(TodayNextUiState(today, entry("e", day = today)), {}) } }

        text("Heute 👵 Oma kommt · ganztägig").assertIsDisplayed()
    }

    @Test
    fun `REQ-CAL-005 no card without an entry`() {
        compose.setContent { FamilyPlannerTheme { TodayNextCard(TodayNextUiState(today), {}) } }

        compose.onAllNodesWithText("Als Nächstes").assertCountEquals(0)
    }
}
