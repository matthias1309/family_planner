package de.familyplanner.android.feature.calendar.ui

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.calendar.domain.DeleteEntryUseCase
import de.familyplanner.android.feature.calendar.domain.LoadCalendarUseCase
import de.familyplanner.android.feature.calendar.domain.LoadEntryUseCase
import de.familyplanner.android.feature.calendar.domain.SaveEntryUseCase
import de.familyplanner.android.feature.calendar.fakes.FakeCalendarRepository
import de.familyplanner.android.feature.calendar.fakes.FakeMemberDirectory
import de.familyplanner.android.feature.calendar.fakes.InMemoryCalendarCache
import de.familyplanner.android.feature.calendar.fakes.childSession
import de.familyplanner.android.feature.calendar.fakes.clock
import de.familyplanner.android.feature.calendar.fakes.entry
import de.familyplanner.android.feature.calendar.fakes.family
import de.familyplanner.android.feature.calendar.fakes.leisureOrigin
import de.familyplanner.android.feature.calendar.fakes.parentSession
import de.familyplanner.android.feature.calendar.fakes.snapshot
import de.familyplanner.android.feature.calendar.fakes.today
import de.familyplanner.android.feature.calendar.ui.edit.EntryEditArgs
import de.familyplanner.android.feature.calendar.ui.edit.EntryEditEvent
import de.familyplanner.android.feature.calendar.ui.edit.EntryEditViewModel
import de.familyplanner.android.feature.calendar.ui.entry.EntryDetailArgs
import de.familyplanner.android.feature.calendar.ui.entry.EntryDetailEvent
import de.familyplanner.android.feature.calendar.ui.entry.EntryDetailViewModel
import de.familyplanner.android.feature.calendar.ui.list.CalendarEvent
import de.familyplanner.android.feature.calendar.ui.list.CalendarMode
import de.familyplanner.android.feature.calendar.ui.list.CalendarViewModel
import de.familyplanner.android.feature.calendar.ui.today.TodayNextViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import java.time.YearMonth
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ViewModelsTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val repository = FakeCalendarRepository(listOf(entry("e-1"), entry("a-1", origin = leisureOrigin)))
    private val cache = InMemoryCalendarCache()
    private val members = FakeMemberDirectory()
    private val sessions = InMemorySessionStore(parentSession)

    private fun load() = LoadCalendarUseCase(repository, members, cache, sessions, clock)

    private fun loadEntry() = LoadEntryUseCase(repository, members, cache, sessions)

    private fun list() = CalendarViewModel(sessions, load(), clock).also { it.onEvent(CalendarEvent.Refresh) }

    private fun detail(id: String) =
        EntryDetailViewModel(EntryDetailArgs(id), sessions, loadEntry(), DeleteEntryUseCase(repository, cache, sessions))
            .also { it.onEvent(EntryDetailEvent.Refresh) }

    private fun edit(id: String?) = EntryEditViewModel(EntryEditArgs(id), loadEntry(), members, SaveEntryUseCase(repository), clock)

    private fun today() = TodayNextViewModel(sessions, load(), clock).also { it.refresh() }

    @Test
    fun `REQ-CAL-001 loads entries and members and switches to the month`() {
        val viewModel = list()

        viewModel.onEvent(CalendarEvent.SetMode(CalendarMode.MONTH))
        viewModel.onEvent(CalendarEvent.ShowMonth(YearMonth.of(2027, 1)))

        val state = viewModel.state.value
        assertEquals(2, state.snapshot?.entries?.size)
        assertEquals(family, state.members)
        assertEquals(CalendarMode.MONTH, state.mode)
        assertEquals(YearMonth.of(2027, 1).atDay(1), state.selectedDay)
        viewModel.onEvent(CalendarEvent.ShowMonth(YearMonth.from(today)))
        assertEquals(today, viewModel.state.value.selectedDay)
    }

    @Test
    fun `REQ-CAL-004 shows the stored calendar before the server answers`() {
        cache.stored = "p-1" to snapshot(entry("old"))
        val gate = CompletableDeferred<Unit>()
        repository.listGate = gate
        val viewModel = list()

        assertEquals(
            listOf(entry("old")),
            viewModel.state.value.snapshot
                ?.entries,
        )
        assertFalse(viewModel.state.value.canAct)

        gate.complete(Unit)
        assertEquals(
            2,
            viewModel.state.value.snapshot
                ?.entries
                ?.size,
        )
        assertTrue(viewModel.state.value.canAct)
    }

    @Test
    fun `REQ-CAL-004 offline shows the stored calendar without writing`() {
        cache.stored = "p-1" to snapshot(entry("old"))
        repository.readFailure = AppError.Network

        val state = list().state.value

        assertTrue(state.isOffline)
        assertFalse(state.canAct)
        assertNull(state.error)
    }

    @Test
    fun `REQ-CAL-004 without a stored calendar the error is shown`() {
        repository.readFailure = AppError.Network

        val state = list().state.value

        assertEquals(AppError.Network, state.error)
        assertNull(state.snapshot)
    }

    @Test
    fun `REQ-CAL-002 children only read`() {
        sessions.setCurrent(childSession)

        assertFalse(list().state.value.canAct)
        assertFalse(detail("e-1").state.value.canEdit)
    }

    @Test
    fun `REQ-CAL-002 source entry cannot be edited in the calendar`() {
        assertTrue(detail("e-1").state.value.canEdit)
        assertFalse(detail("a-1").state.value.canEdit)
    }

    @Test
    fun `REQ-CAL-002 parent deletes a free entry after confirmation`() {
        val viewModel = detail("e-1")

        viewModel.onEvent(EntryDetailEvent.AskDelete)
        assertTrue(viewModel.state.value.isConfirmingDelete)
        viewModel.onEvent(EntryDetailEvent.ConfirmDelete)

        assertTrue(viewModel.state.value.isDeleted)
        assertTrue("delete e-1" in repository.calls)
    }

    @Test
    fun `an already deleted entry counts as deleted, other errors are shown`() {
        repository.failure = AppError.NotFound
        assertTrue(
            detail("e-1")
                .also { it.onEvent(EntryDetailEvent.ConfirmDelete) }
                .state.value.isDeleted,
        )

        repository.failure = AppError.Forbidden
        val refused = detail("e-1").also { it.onEvent(EntryDetailEvent.ConfirmDelete) }.state.value
        assertFalse(refused.isDeleted)
        assertEquals(AppError.Forbidden, refused.error)
    }

    @Test
    fun `a vanished entry is not shown`() {
        val state = detail("gone").state.value

        assertNull(state.detail)
        assertEquals(AppError.NotFound, state.error)
    }

    @Test
    fun `REQ-CAL-002 parent creates a free all-day entry for everyone`() {
        val viewModel = edit(null)

        viewModel.onEvent(EntryEditEvent.TitleChanged("Oma kommt"))
        viewModel.onEvent(EntryEditEvent.Save)

        assertTrue(viewModel.state.value.isSaved)
        assertEquals("create", repository.calls.last())
        assertEquals(ScheduleDraft(today, participantIds = listOf("p-1", "c-1")), repository.savedDraft?.schedule)
    }

    @Test
    fun `REQ-CAL-002 changing an entry starts from its values and keeps server errors`() {
        val viewModel = edit("e-1")
        assertEquals("Oma kommt", viewModel.state.value.draft.title)
        repository.failure = AppError.Conflict("Zu spät")

        viewModel.onEvent(EntryEditEvent.EmojiChanged("🎂"))
        viewModel.onEvent(EntryEditEvent.NoteChanged("Kuchen"))
        viewModel.onEvent(EntryEditEvent.Save)

        assertEquals("update e-1", repository.calls.last())
        assertEquals(AppError.Conflict("Zu spät"), viewModel.state.value.error)
        assertFalse(viewModel.state.value.isSaved)
    }

    @Test
    fun `REQ-CAL-002 invalid input is not sent`() {
        val viewModel = edit(null)
        viewModel.onEvent(EntryEditEvent.TitleChanged("x"))
        viewModel.onEvent(EntryEditEvent.ScheduleChanged(ScheduleDraft(today)))

        viewModel.onEvent(EntryEditEvent.Save)

        assertNotNull(viewModel.state.value.error)
        assertFalse("create" in repository.calls)
    }

    @Test
    fun `the form is locked until it could be loaded`() {
        members.result = ApiResult.Failure(AppError.Network)
        val viewModel = edit(null)

        assertEquals(AppError.Network, viewModel.state.value.loadError)
        assertFalse(viewModel.state.value.canSave)
        assertEquals(AppError.Network, edit("e-1").state.value.loadError)

        members.result = ApiResult.Success(family)
        viewModel.onEvent(EntryEditEvent.Retry)
        assertNull(viewModel.state.value.loadError)
    }

    @Test
    fun `REQ-CAL-005 shows my next entry within seven days`() {
        repository.entries = listOf(entry("e-2", day = today.plusDays(3)), entry("e-1"))

        assertEquals(
            "e-1",
            today()
                .state.value.entry
                ?.id,
        )
    }

    @Test
    fun `REQ-CAL-005 shows no entry beyond seven days`() {
        repository.entries = listOf(entry("e-2", day = today.plusDays(7)))

        assertNull(today().state.value.entry)
    }

    @Test
    fun `REQ-CAL-005 works offline from the stored calendar`() {
        cache.stored = "p-1" to snapshot(entry("old"))
        repository.readFailure = AppError.Network

        assertEquals(
            "old",
            today()
                .state.value.entry
                ?.id,
        )
    }

    @Test
    fun `REQ-CAL-002 a deleted entry does not flash up again while reloading`() {
        val viewModel = list()
        cache.stored = cache.stored?.let { (owner, old) -> owner to old.copy(entries = old.entries.drop(1)) }
        repository.listGate = CompletableDeferred()

        viewModel.onEvent(CalendarEvent.Refresh)

        assertEquals(
            listOf("a-1"),
            viewModel.state.value.snapshot
                ?.entries
                ?.map { it.id },
        )
    }

    @Test
    fun `REQ-CAL-004 a stored calendar with any server error is read only`() {
        cache.stored = "p-1" to snapshot(entry("old"))
        repository.readFailure = AppError.RateLimited

        val state = list().state.value

        assertFalse(state.canAct)
        assertEquals(AppError.RateLimited, state.error)
    }
}
