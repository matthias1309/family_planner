package de.familyplanner.android.feature.tasks.ui

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.feature.tasks.domain.board.CardAction
import de.familyplanner.android.feature.tasks.domain.board.LoadBoardUseCase
import de.familyplanner.android.feature.tasks.domain.board.MoveCardUseCase
import de.familyplanner.android.feature.tasks.domain.board.RemoveCardUseCase
import de.familyplanner.android.feature.tasks.domain.board.SetDueDateUseCase
import de.familyplanner.android.feature.tasks.domain.board.SetNoteUseCase
import de.familyplanner.android.feature.tasks.domain.board.TaskStatus
import de.familyplanner.android.feature.tasks.fakes.FakeTaskRepository
import de.familyplanner.android.feature.tasks.fakes.InMemoryBoardCache
import de.familyplanner.android.feature.tasks.fakes.card
import de.familyplanner.android.feature.tasks.fakes.childSession
import de.familyplanner.android.feature.tasks.fakes.lane
import de.familyplanner.android.feature.tasks.fakes.networkDown
import de.familyplanner.android.feature.tasks.fakes.noon
import de.familyplanner.android.feature.tasks.fakes.parentSession
import de.familyplanner.android.feature.tasks.ui.board.BoardEvent
import de.familyplanner.android.feature.tasks.ui.board.BoardTab
import de.familyplanner.android.feature.tasks.ui.board.BoardViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val repository = FakeTaskRepository()
    private val cache = InMemoryBoardCache()
    private val clock = java.time.Clock.fixed(noon, java.time.ZoneOffset.UTC)
    private val todo = card("a", title = "Bad")
    private val review = card("r", status = TaskStatus.REVIEW, reportedAt = java.time.Instant.parse("2026-10-24T11:00:00Z"))

    private fun viewModel(session: de.familyplanner.android.core.data.session.Session = childSession): BoardViewModel {
        val sessions = InMemorySessionStore(session)
        return BoardViewModel(
            sessions,
            LoadBoardUseCase(repository, cache, sessions),
            MoveCardUseCase(repository, cache, sessions),
            RemoveCardUseCase(repository, cache, sessions),
            SetDueDateUseCase(repository, cache, sessions, clock),
            SetNoteUseCase(repository, cache, sessions),
            clock,
        )
    }

    private fun seedBoard() {
        repository.boardResult = ApiResult.Success(listOf(lane("c-1", "Ben", todo, review), lane("c-2", "Lea", card("l", "c-2"))))
    }

    // ---- Gespeicherter Stand beim Öffnen (ADR-0018) ----

    @Test
    fun `REQ-TASK-021 reopened board shows the stored board before the server answers`() {
        seedBoard()
        viewModel()
        repository.boardGate = CompletableDeferred()

        val state = viewModel().state.value

        assertEquals(listOf("Ben", "Lea"), state.tabs.map { (it as BoardTab.Lane).lane.name })
        assertTrue(state.isLoading)
        assertTrue(state.isRefreshingStored)
        assertFalse(state.isOffline)
    }

    @Test
    fun `REQ-TASK-021 stored board offers no card actions until the fresh board arrives`() {
        seedBoard()
        viewModel()
        repository.boardGate = CompletableDeferred()

        val state = viewModel().state.value

        assertTrue(state.actionsFor(todo).isEmpty())
    }

    @Test
    fun `REQ-TASK-021 fresh board replaces the stored board and allows actions`() {
        seedBoard()
        viewModel()
        val gate = CompletableDeferred<Unit>()
        repository.boardGate = gate
        repository.boardResult = ApiResult.Success(listOf(lane("c-1", "Ben", todo, card("n", title = "Neu"))))
        val vm = viewModel()

        gate.complete(Unit)

        val lane = (vm.state.value.selectedTabContent as BoardTab.Lane).lane
        assertTrue(lane.cards.any { it.id == "n" })
        assertFalse(vm.state.value.isRefreshingStored)
        assertFalse(vm.state.value.isLoading)
        assertTrue(
            vm.state.value
                .actionsFor(todo)
                .isNotEmpty(),
        )
    }

    @Test
    fun `REQ-TASK-021 stored board turns offline when the reload fails`() {
        seedBoard()
        viewModel()
        val gate = CompletableDeferred<Unit>()
        repository.boardGate = gate
        repository.boardResult = ApiResult.Failure(AppError.Network)
        val vm = viewModel()

        gate.complete(Unit)

        assertTrue(vm.state.value.isOffline)
        assertFalse(vm.state.value.isRefreshingStored)
    }

    @Test
    fun `REQ-TASK-021 refresh of a shown board does not fall back to the stored board`() {
        seedBoard()
        val vm = viewModel()
        repository.boardGate = CompletableDeferred()

        vm.onEvent(BoardEvent.Refresh)

        assertTrue(vm.state.value.isLoading)
        assertFalse(vm.state.value.isRefreshingStored)
        assertTrue(vm.state.value.canAct)
    }

    @Test
    fun `REQ-TASK-021 rejected reload hides the stored board and shows the error`() {
        seedBoard()
        viewModel()
        val gate = CompletableDeferred<Unit>()
        repository.boardGate = gate
        repository.boardResult = ApiResult.Failure(AppError.Forbidden)
        val vm = viewModel()

        gate.complete(Unit)

        assertTrue(
            vm.state.value.tabs
                .isEmpty(),
        )
        assertFalse(vm.state.value.isRefreshingStored)
        assertEquals(AppError.Forbidden, vm.state.value.error)
    }

    @Test
    fun `REQ-TASK-022 board view model reports a card and shows it in review`() {
        seedBoard()
        val vm = viewModel()

        vm.onEvent(BoardEvent.Act(todo, CardAction.REPORT))

        val lane = (vm.state.value.selectedTabContent as BoardTab.Lane).lane
        assertTrue(
            vm.state.value
                .sectionsOf(lane)
                .review
                .any { it.id == "a" },
        )
        assertFalse(vm.state.value.isBusy)
    }

    @Test
    fun `REQ-TASK-021 a child sees the own lane first and parents the review tab`() {
        seedBoard()

        assertEquals(
            listOf("Ben", "Lea"),
            viewModel()
                .state.value.tabs
                .map { (it as BoardTab.Lane).lane.name },
        )
        val parentTabs = viewModel(parentSession).state.value.tabs
        assertEquals(BoardTab.Review, parentTabs.first())
        assertEquals(3, parentTabs.size)
    }

    @Test
    fun `REQ-TASK-023 conflict reloads the board and shows the message`() {
        seedBoard()
        val vm = viewModel(parentSession)
        repository.moveResult = { ApiResult.Failure(AppError.Conflict("Die Aufgabe ist schon erledigt")) }
        val loads = repository.boardCalls

        vm.onEvent(BoardEvent.Act(review, CardAction.ACCEPT))

        assertEquals(AppError.Conflict("Die Aufgabe ist schon erledigt"), vm.state.value.actionError)
        assertEquals(loads + 1, repository.boardCalls)
    }

    @Test
    fun `REQ-TASK-023 reject dialog sends optional reason`() {
        seedBoard()
        val vm = viewModel(parentSession)

        vm.onEvent(BoardEvent.Act(review, CardAction.REJECT))
        assertEquals(review, vm.state.value.rejecting)
        vm.onEvent(BoardEvent.ConfirmReject)

        assertEquals(listOf<Pair<String, String?>>("r" to null), repository.rejections)
        assertNull(vm.state.value.rejecting)
    }

    @Test
    fun `REQ-TASK-023 reject dialog passes the typed reason`() {
        seedBoard()
        val vm = viewModel(parentSession)

        vm.onEvent(BoardEvent.Act(review, CardAction.REJECT))
        vm.onEvent(BoardEvent.RejectReasonChanged("Unter dem Bett"))
        vm.onEvent(BoardEvent.ConfirmReject)

        assertEquals(listOf<Pair<String, String?>>("r" to "Unter dem Bett"), repository.rejections)
    }

    @Test
    fun `REQ-TASK-024 direct accept and remove ask for confirmation first`() {
        seedBoard()
        val vm = viewModel(parentSession)

        vm.onEvent(BoardEvent.Act(todo, CardAction.ACCEPT_DIRECTLY))
        assertEquals(todo to CardAction.ACCEPT_DIRECTLY, vm.state.value.confirming)
        assertTrue(repository.moves.isEmpty())
        vm.onEvent(BoardEvent.DismissDialog)
        assertNull(vm.state.value.confirming)

        vm.onEvent(BoardEvent.Act(todo, CardAction.REMOVE))
        vm.onEvent(BoardEvent.ConfirmAction)

        assertEquals(listOf("a"), repository.removed)
        assertTrue(
            vm.state.value.lanes
                .flatMap { it.cards }
                .none { it.id == "a" },
        )
    }

    @Test
    fun `REQ-TASK-021 offline board disables actions and shows sync time`() {
        cache.seed("c-1", lane("c-1", "Ben", todo))
        repository.boardResult = networkDown

        val vm = viewModel()

        assertTrue(vm.state.value.isOffline)
        assertEquals(emptyList(), vm.state.value.actionsFor(todo))
        assertIs<BoardTab.Lane>(vm.state.value.selectedTabContent)
        assertTrue(vm.state.value.syncedAt != null)
    }

    @Test
    fun `REQ-TASK-021 failed load without a stored board shows the error`() {
        repository.boardResult = networkDown

        val vm = viewModel()

        assertEquals(AppError.Network, vm.state.value.error)
        assertTrue(
            vm.state.value.tabs
                .isEmpty(),
        )
    }

    @Test
    fun `REQ-TASK-021 selected tab is clamped when a lane disappears`() {
        seedBoard()
        val vm = viewModel(parentSession)
        vm.onEvent(BoardEvent.SelectTab(2))
        repository.boardResult = ApiResult.Success(listOf(lane("c-1", "Ben")))

        vm.onEvent(BoardEvent.Refresh)

        assertEquals(1, vm.state.value.selectedIndex)
        assertEquals(1, vm.state.value.selectedTab)
    }

    @Test
    fun `REQ-TASK-026 parent opens the due dialog and sets a due date`() {
        seedBoard()
        val vm = viewModel(parentSession)
        val due = noon.plusSeconds(3600)

        vm.onEvent(BoardEvent.Act(todo, CardAction.SET_DUE_DATE))
        assertEquals(todo, vm.state.value.editingDue)
        vm.onEvent(BoardEvent.ConfirmDueDate(due))

        assertEquals(listOf("a" to due), repository.dueDates)
        assertEquals(null, vm.state.value.editingDue)
        assertEquals(
            due,
            vm.state.value.lanes
                .first()
                .cards
                .first { it.id == "a" }
                .dueAt,
        )
    }

    @Test
    fun `REQ-TASK-026 parent removes a due date with null`() {
        seedBoard()
        val vm = viewModel(parentSession)

        vm.onEvent(BoardEvent.Act(todo, CardAction.SET_DUE_DATE))
        vm.onEvent(BoardEvent.ConfirmDueDate(null))

        assertEquals(listOf<Pair<String, java.time.Instant?>>("a" to null), repository.dueDates)
    }

    @Test
    fun `REQ-TASK-028 putting back a self-assigned card removes it without confirmation`() {
        val own = card("s", selfAssigned = true)
        repository.boardResult = ApiResult.Success(listOf(lane("c-1", "Ben", own)))
        val vm = viewModel()

        vm.onEvent(BoardEvent.Act(own, CardAction.PUT_BACK))

        assertEquals(listOf("s"), repository.removed)
        assertEquals(
            emptyList(),
            vm.state.value.lanes
                .first()
                .cards,
        )
    }

    @Test
    fun `REQ-TASK-027 overdue todo moves to the top using the clock`() {
        val late = card("late", dueAt = noon.minusSeconds(60))
        repository.boardResult = ApiResult.Success(listOf(lane("c-1", "Ben", todo, late)))
        val vm = viewModel()

        val state = vm.state.value
        val todos = state.sectionsOf(state.lanes.first()).todo

        assertEquals(listOf("late", "a"), todos.map { it.id })
        assertTrue(state.isOverdue(late))
    }

    @Test
    fun `REQ-TASK-029 parent opens the note dialog, saves and removes the note`() {
        seedBoard()
        val vm = viewModel(parentSession)

        fun note() =
            vm.state.value.lanes
                .first()
                .cards
                .first { it.id == "a" }
                .note

        vm.onEvent(BoardEvent.Act(todo, CardAction.SET_NOTE))
        assertEquals(todo, vm.state.value.editingNote)
        vm.onEvent(BoardEvent.ConfirmNote("Heizung"))
        assertNull(vm.state.value.editingNote)
        assertEquals("Heizung", note())

        vm.onEvent(BoardEvent.Act(todo, CardAction.SET_NOTE))
        vm.onEvent(BoardEvent.ConfirmNote(null))
        assertNull(note())
        assertEquals(listOf<Pair<String, String?>>("a" to "Heizung", "a" to null), repository.noteChanges)
    }

    @Test
    fun `REQ-TASK-029 dismissing the note dialog sends nothing`() {
        seedBoard()
        val vm = viewModel(parentSession)

        vm.onEvent(BoardEvent.Act(todo, CardAction.SET_NOTE))
        vm.onEvent(BoardEvent.DismissDialog)

        assertNull(vm.state.value.editingNote)
        assertTrue(repository.noteChanges.isEmpty())
    }

    @Test
    fun `REQ-TASK-029 a conflict on the note shows the error and reloads the board`() {
        seedBoard()
        val vm = viewModel(parentSession)
        val conflict = AppError.Conflict("Die Aufgabe ist schon erledigt")
        repository.noteResult = { _, _ -> ApiResult.Failure(conflict) }
        val calls = repository.boardCalls

        vm.onEvent(BoardEvent.Act(todo, CardAction.SET_NOTE))
        vm.onEvent(BoardEvent.ConfirmNote("x"))

        assertEquals(conflict, vm.state.value.actionError)
        assertEquals(calls + 1, repository.boardCalls)
    }
}
