package de.familyplanner.android.feature.leisure.ui

import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.feature.leisure.domain.activity.notice.SyncActivityNoticesUseCase
import de.familyplanner.android.feature.leisure.domain.diary.CompleteActivityUseCase
import de.familyplanner.android.feature.leisure.domain.diary.DeleteDiaryEntryUseCase
import de.familyplanner.android.feature.leisure.domain.diary.DiaryRating
import de.familyplanner.android.feature.leisure.domain.diary.LoadDiaryEntryUseCase
import de.familyplanner.android.feature.leisure.domain.diary.LoadDiaryUseCase
import de.familyplanner.android.feature.leisure.domain.diary.Mood
import de.familyplanner.android.feature.leisure.domain.diary.RateDiaryEntryUseCase
import de.familyplanner.android.feature.leisure.fakes.FakeActivityNotifier
import de.familyplanner.android.feature.leisure.fakes.FakeActivityRepository
import de.familyplanner.android.feature.leisure.fakes.FakeDiaryRepository
import de.familyplanner.android.feature.leisure.fakes.FakeMemberDirectory
import de.familyplanner.android.feature.leisure.fakes.InMemoryActivityNoticeStore
import de.familyplanner.android.feature.leisure.fakes.activity
import de.familyplanner.android.feature.leisure.fakes.childSession
import de.familyplanner.android.feature.leisure.fakes.clock
import de.familyplanner.android.feature.leisure.fakes.diaryEntry
import de.familyplanner.android.feature.leisure.fakes.parentSession
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEntryArgs
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEntryEvent
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEntryViewModel
import de.familyplanner.android.feature.leisure.ui.diary.DiaryEvent
import de.familyplanner.android.feature.leisure.ui.diary.DiaryViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiaryViewModelsTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val due = activity("x", participantIds = listOf("p-1", "c-1", "gone"))
    private val activities = FakeActivityRepository().also { it.due = listOf(due) }
    private val diary = FakeDiaryRepository(listOf(diaryEntry("d")))
    private val members = FakeMemberDirectory()
    private val sessions = InMemorySessionStore(parentSession)
    private val sync =
        SyncActivityNoticesUseCase(sessions, activities, InMemoryActivityNoticeStore(), FakeActivityNotifier(), diary, clock)

    private fun board() =
        DiaryViewModel(sessions, LoadDiaryUseCase(diary, activities, members), CompleteActivityUseCase(diary, sync))
            .also { it.onEvent(DiaryEvent.Refresh) }

    private fun entry(id: String = "d") =
        DiaryEntryViewModel(
            DiaryEntryArgs(id),
            sessions,
            LoadDiaryEntryUseCase(diary, members),
            RateDiaryEntryUseCase(diary),
            DeleteDiaryEntryUseCase(diary),
        ).also { it.onEvent(DiaryEntryEvent.Refresh) }

    private fun DiaryViewModel.completion() = state.value.completing

    @Test
    fun `REQ-LEIS-020 parent completes a due activity with the planned participants`() {
        val viewModel = board()

        viewModel.onEvent(DiaryEvent.StartComplete(due))
        assertEquals(listOf("p-1", "c-1"), viewModel.completion()?.participantIds)
        activities.due = emptyList()
        viewModel.onEvent(DiaryEvent.ConfirmComplete)

        assertTrue("complete x [p-1, c-1]" in diary.calls)
        assertNull(viewModel.completion())
        val board = viewModel.state.value.board
        assertEquals(emptyList(), board?.due)
        assertEquals(listOf("new", "d"), board?.entries?.map { it.id })
    }

    @Test
    fun `REQ-LEIS-020 the dialog keeps the chosen participants and can be dismissed`() {
        val viewModel = board()
        viewModel.onEvent(DiaryEvent.StartComplete(due))

        viewModel.onEvent(DiaryEvent.CompletionParticipantsChanged(listOf("c-2")))
        assertEquals(listOf("c-2"), viewModel.completion()?.participantIds)
        viewModel.onEvent(DiaryEvent.DismissDialog)

        assertNull(viewModel.completion())
        assertTrue(diary.calls.none { it.startsWith("complete") })
    }

    @Test
    fun `REQ-LEIS-020 nobody selected is reported in the dialog`() {
        val viewModel = board()
        viewModel.onEvent(DiaryEvent.StartComplete(due))
        viewModel.onEvent(DiaryEvent.CompletionParticipantsChanged(emptyList()))

        viewModel.onEvent(DiaryEvent.ConfirmComplete)

        assertIs<AppError.Validation>(viewModel.completion()?.error)
    }

    @Test
    fun `REQ-LEIS-020 a conflicting completion closes the dialog and reloads`() {
        val viewModel = board()
        viewModel.onEvent(DiaryEvent.StartComplete(due))
        diary.failure = AppError.Conflict("Schon erledigt")
        val loads = diary.calls.count { it == "list" }

        viewModel.onEvent(DiaryEvent.ConfirmComplete)

        assertNull(viewModel.completion())
        assertEquals(AppError.Conflict("Schon erledigt"), viewModel.state.value.error)
        assertEquals(loads + 1, diary.calls.count { it == "list" })
    }

    @Test
    fun `REQ-LEIS-023 a failing diary is reported`() {
        diary.listFailure = AppError.Network

        val state = board().state.value

        assertEquals(AppError.Network, state.error)
        assertNull(state.board)
    }

    @Test
    fun `REQ-LEIS-021 rating replaces the entry and keeps the form`() {
        val viewModel = entry()

        viewModel.onEvent(DiaryEntryEvent.MoodSelected(Mood.LOVED))
        viewModel.onEvent(DiaryEntryEvent.CommentChanged("Nächstes Mal länger!"))
        viewModel.onEvent(DiaryEntryEvent.SaveRating)

        assertTrue("rate d LOVED Nächstes Mal länger!" in diary.calls)
        val state = viewModel.state.value
        assertEquals(
            listOf(DiaryRating("p-1", Mood.LOVED, "Nächstes Mal länger!")),
            state.detail?.entry?.ratings,
        )
        assertEquals(Mood.LOVED, state.mood)
        assertEquals("Nächstes Mal länger!", state.comment)
    }

    @Test
    fun `REQ-LEIS-021 the form starts with the own rating`() {
        diary.entries = listOf(diaryEntry("d", ratings = listOf(DiaryRating("p-1", Mood.OKAY, "Ging so"))))

        val state = entry().state.value

        assertEquals(Mood.OKAY, state.mood)
        assertEquals("Ging so", state.comment)
    }

    @Test
    fun `REQ-LEIS-021 reload does not overwrite an unsaved rating`() {
        val viewModel = entry()
        viewModel.onEvent(DiaryEntryEvent.MoodSelected(Mood.LIKED))
        viewModel.onEvent(DiaryEntryEvent.CommentChanged("Entwurf"))

        viewModel.onEvent(DiaryEntryEvent.Refresh)

        assertEquals(Mood.LIKED, viewModel.state.value.mood)
        assertEquals("Entwurf", viewModel.state.value.comment)
    }

    @Test
    fun `REQ-LEIS-021 a failed rating keeps the form and the sentence is limited`() {
        val viewModel = entry()
        viewModel.onEvent(DiaryEntryEvent.MoodSelected(Mood.LIKED))
        viewModel.onEvent(DiaryEntryEvent.CommentChanged("a".repeat(250)))
        diary.failure = AppError.Network

        viewModel.onEvent(DiaryEntryEvent.SaveRating)

        val state = viewModel.state.value
        assertEquals(AppError.Network, state.error)
        assertEquals(Mood.LIKED, state.mood)
        assertEquals(200, state.comment.length)
    }

    @Test
    fun `REQ-LEIS-021 a validation error stays at the form`() {
        val viewModel = entry()
        diary.failure = AppError.Validation("Zu lang")
        viewModel.onEvent(DiaryEntryEvent.MoodSelected(Mood.LIKED))

        viewModel.onEvent(DiaryEntryEvent.SaveRating)

        assertEquals(AppError.Validation("Zu lang"), viewModel.state.value.ratingError)
    }

    @Test
    fun `REQ-LEIS-020 parent deletes an entry after confirmation`() {
        val viewModel = entry()

        viewModel.onEvent(DiaryEntryEvent.AskDelete)
        assertTrue(viewModel.state.value.isConfirmingDelete)
        viewModel.onEvent(DiaryEntryEvent.ConfirmDelete)

        assertTrue("delete d" in diary.calls)
        assertTrue(viewModel.state.value.isDeleted)
    }

    @Test
    fun `REQ-LEIS-020 a child cannot delete`() {
        sessions.setCurrent(childSession)
        val viewModel = entry()

        viewModel.onEvent(DiaryEntryEvent.AskDelete)
        viewModel.onEvent(DiaryEntryEvent.ConfirmDelete)

        assertTrue(diary.calls.none { it.startsWith("delete") })
    }

    @Test
    fun `REQ-LEIS-023 a deleted entry is not shown any more`() {
        val viewModel = entry()
        diary.entries = emptyList()

        viewModel.onEvent(DiaryEntryEvent.Refresh)

        assertNull(viewModel.state.value.detail)
        assertEquals(AppError.NotFound, viewModel.state.value.error)
    }

    @Test
    fun `REQ-LEIS-021 a reload started before saving does not bring the old rating back`() {
        val viewModel = entry()
        val gate = CompletableDeferred<Unit>()
        diary.getGate = gate
        viewModel.onEvent(DiaryEntryEvent.Refresh)
        viewModel.onEvent(DiaryEntryEvent.MoodSelected(Mood.LOVED))

        viewModel.onEvent(DiaryEntryEvent.SaveRating)
        gate.complete(Unit)

        assertEquals(Mood.LOVED, viewModel.state.value.mood)
        assertEquals(
            listOf(Mood.LOVED),
            viewModel.state.value.detail
                ?.entry
                ?.ratings
                ?.map { it.mood },
        )
    }

    @Test
    fun `REQ-LEIS-020 the dialog cannot be dismissed while completing`() {
        val gate = CompletableDeferred<Unit>()
        diary.completeGate = gate
        val viewModel = board()
        viewModel.onEvent(DiaryEvent.StartComplete(due))
        viewModel.onEvent(DiaryEvent.ConfirmComplete)

        viewModel.onEvent(DiaryEvent.DismissDialog)
        assertNotNull(viewModel.completion())
        gate.complete(Unit)

        assertNull(viewModel.completion())
    }
}
