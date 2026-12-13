package de.familyplanner.android.feature.leisure.ui

import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.feature.leisure.domain.DeleteIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.IdeaCost
import de.familyplanner.android.feature.leisure.domain.IdeaDuration
import de.familyplanner.android.feature.leisure.domain.IdeaFilter
import de.familyplanner.android.feature.leisure.domain.IdeaSetting
import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import de.familyplanner.android.feature.leisure.domain.LoadIdeaBoardUseCase
import de.familyplanner.android.feature.leisure.domain.LoadIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.ReviewIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.SaveIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.VoteIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.activity.CancelActivityUseCase
import de.familyplanner.android.feature.leisure.domain.activity.notice.SyncActivityNoticesUseCase
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSnapshot
import de.familyplanner.android.feature.leisure.fakes.FakeActivityNotifier
import de.familyplanner.android.feature.leisure.fakes.FakeActivityRepository
import de.familyplanner.android.feature.leisure.fakes.FakeDiaryRepository
import de.familyplanner.android.feature.leisure.fakes.FakeIdeaRepository
import de.familyplanner.android.feature.leisure.fakes.FakeLeisureSync
import de.familyplanner.android.feature.leisure.fakes.FakeMemberDirectory
import de.familyplanner.android.feature.leisure.fakes.InMemoryActivityNoticeStore
import de.familyplanner.android.feature.leisure.fakes.InMemoryIdeaNoticeStore
import de.familyplanner.android.feature.leisure.fakes.VERSION
import de.familyplanner.android.feature.leisure.fakes.activity
import de.familyplanner.android.feature.leisure.fakes.childSession
import de.familyplanner.android.feature.leisure.fakes.idea
import de.familyplanner.android.feature.leisure.fakes.noon
import de.familyplanner.android.feature.leisure.fakes.parentSession
import de.familyplanner.android.feature.leisure.ui.detail.IdeaActions
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailArgs
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailEvent
import de.familyplanner.android.feature.leisure.ui.detail.IdeaDetailViewModel
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditArgs
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditEvent
import de.familyplanner.android.feature.leisure.ui.edit.IdeaEditViewModel
import de.familyplanner.android.feature.leisure.ui.list.IdeaListEvent
import de.familyplanner.android.feature.leisure.ui.list.IdeaListViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ViewModelsTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val pending = idea("p", title = "Zoo", status = IdeaStatus.PENDING)
    private val repository =
        FakeIdeaRepository(listOf(idea("a", voterIds = listOf("x")), idea("b", createdAt = noon.minusSeconds(9)), pending))
    private val members = FakeMemberDirectory()
    private val sync = FakeLeisureSync()
    private val activities = FakeActivityRepository()
    private val sessions = InMemorySessionStore(parentSession)
    private val noticeSync =
        SyncActivityNoticesUseCase(sessions, activities, InMemoryActivityNoticeStore(), FakeActivityNotifier(), FakeDiaryRepository())

    private fun list() =
        IdeaListViewModel(
            sessions,
            LoadIdeaBoardUseCase(repository, members, activities),
            ReviewIdeaUseCase(repository, sync),
            VoteIdeaUseCase(repository),
        ).also { it.onEvent(IdeaListEvent.Refresh) }

    private fun detail(id: String) =
        IdeaDetailViewModel(
            IdeaDetailArgs(id),
            sessions,
            LoadIdeaUseCase(repository, members, activities),
            IdeaActions(
                DeleteIdeaUseCase(repository, sync),
                ReviewIdeaUseCase(repository, sync),
                VoteIdeaUseCase(repository),
                CancelActivityUseCase(activities, noticeSync),
            ),
        ).also { it.onEvent(IdeaDetailEvent.Refresh) }

    private fun edit(id: String?) =
        IdeaEditViewModel(IdeaEditArgs(id), sessions, LoadIdeaUseCase(repository, members, activities), SaveIdeaUseCase(repository, sync))

    @Test
    fun `REQ-LEIS-011 parent cancels an activity after confirmation`() {
        activities.activities = listOf(activity("x", ideaId = "a"))
        val viewModel = detail("a")
        val planned =
            viewModel.state.value.detail
                ?.activities
                ?.single()
        assertNotNull(planned)

        viewModel.onEvent(IdeaDetailEvent.AskCancel(planned))
        assertEquals(planned, viewModel.state.value.cancelling)
        viewModel.onEvent(IdeaDetailEvent.ConfirmCancel)

        assertNull(viewModel.state.value.cancelling)
        assertEquals(
            emptyList(),
            viewModel.state.value.detail
                ?.activities,
        )
        assertTrue("cancel x" in activities.calls)
    }

    @Test
    fun `REQ-LEIS-011 a conflicting cancellation is reported and reloaded`() {
        activities.activities = listOf(activity("x", ideaId = "a"))
        val viewModel = detail("a")
        activities.failure = AppError.Conflict("Schon abgesagt")
        val loads = activities.calls.count { it == "list" }

        viewModel.onEvent(IdeaDetailEvent.AskCancel(activity("x", ideaId = "a")))
        viewModel.onEvent(IdeaDetailEvent.ConfirmCancel)

        assertEquals(AppError.Conflict("Schon abgesagt"), viewModel.state.value.error)
        assertEquals(loads + 1, activities.calls.count { it == "list" })
    }

    @Test
    fun `REQ-LEIS-004 list shows sections and applies the filter`() {
        val viewModel = list()

        assertEquals(
            listOf("p"),
            viewModel.state.value.sections
                ?.pending
                ?.map { it.id },
        )
        viewModel.onEvent(IdeaListEvent.SetFilter(IdeaFilter(cost = IdeaCost.FREE)))

        assertEquals(
            emptyList(),
            viewModel.state.value.sections
                ?.approved,
        )
    }

    @Test
    fun `REQ-LEIS-005 voting replaces the idea and sorts again without reloading`() {
        sessions.setCurrent(childSession)
        repository.ideas = listOf(idea("a", voterIds = listOf("x")), idea("b", voterIds = listOf("y"), createdAt = noon.minusSeconds(9)))
        val viewModel = list()

        viewModel.onEvent(IdeaListEvent.ToggleVote(repository.ideas[1]))

        assertEquals(
            listOf("b", "a"),
            viewModel.state.value.board
                ?.ideas
                ?.map { it.id },
        )
        assertEquals(listOf("list", "vote b"), repository.calls)
    }

    @Test
    fun `REQ-LEIS-005 a failed vote shows the error and reloads on conflict`() {
        val viewModel = list()
        repository.failure = AppError.Conflict("Nur freigegebene Ideen")

        viewModel.onEvent(IdeaListEvent.ToggleVote(repository.ideas[0]))

        assertEquals(AppError.Conflict("Nur freigegebene Ideen"), viewModel.state.value.error)
        assertEquals(2, repository.calls.count { it == "list" })
    }

    @Test
    fun `REQ-LEIS-002 approving sends the loaded version and reloads`() {
        val viewModel = list()

        viewModel.onEvent(IdeaListEvent.Approve(pending))

        assertTrue("approve p $VERSION" in repository.calls)
        assertEquals(2, repository.calls.count { it == "list" })
    }

    @Test
    fun `REQ-LEIS-002 a stale approval reloads and explains`() {
        val viewModel = list()
        repository.failure = AppError.Conflict("geändert")

        viewModel.onEvent(IdeaListEvent.Approve(pending))

        assertTrue(viewModel.state.value.isStale)
        assertNull(viewModel.state.value.error)
        assertEquals(2, repository.calls.count { it == "list" })
    }

    @Test
    fun `REQ-LEIS-002 rejecting keeps validation errors in the dialog`() {
        val viewModel = list()
        viewModel.onEvent(IdeaListEvent.StartReject(pending))
        viewModel.onEvent(IdeaListEvent.RejectReasonChanged("x".repeat(250)))
        assertEquals(
            200,
            viewModel.state.value.rejecting
                ?.reason
                ?.length,
        )
        repository.failure = AppError.Validation("zu lang")

        viewModel.onEvent(IdeaListEvent.ConfirmReject)
        assertEquals(
            AppError.Validation("zu lang"),
            viewModel.state.value.rejecting
                ?.error,
        )
        repository.failure = null
        viewModel.onEvent(IdeaListEvent.ConfirmReject)

        assertNull(viewModel.state.value.rejecting)
    }

    @Test
    fun `REQ-LEIS-002 other review errors close the dialog`() {
        val viewModel = list()
        viewModel.onEvent(IdeaListEvent.StartReject(pending))
        viewModel.onEvent(IdeaListEvent.RejectReasonChanged("nein"))
        repository.failure = AppError.Forbidden

        viewModel.onEvent(IdeaListEvent.ConfirmReject)

        assertNull(viewModel.state.value.rejecting)
        assertEquals(AppError.Forbidden, viewModel.state.value.error)
        viewModel.onEvent(IdeaListEvent.DismissDialog)
    }

    @Test
    fun `REQ-LEIS-004 a failed load keeps the error`() {
        repository.listFailure = AppError.Network

        assertEquals(AppError.Network, list().state.value.error)
    }

    @Test
    fun `REQ-LEIS-003 deleting marks the detail page as done`() {
        val viewModel = detail("a")
        viewModel.onEvent(IdeaDetailEvent.AskDelete)
        assertTrue(viewModel.state.value.isConfirmingDelete)

        viewModel.onEvent(IdeaDetailEvent.ConfirmDelete)

        assertTrue(viewModel.state.value.isDeleted)
        assertTrue("delete a" in repository.calls)
    }

    @Test
    fun `REQ-LEIS-003 a vanished idea is not shown any more`() {
        val viewModel = detail("a")
        repository.ideas = emptyList()
        repository.failure = AppError.NotFound

        viewModel.onEvent(IdeaDetailEvent.ConfirmDelete)

        assertNull(viewModel.state.value.detail)
        assertEquals(AppError.NotFound, viewModel.state.value.error)
    }

    @Test
    fun `REQ-LEIS-002 detail review sends the version and handles conflicts`() {
        val viewModel = detail("p")
        viewModel.onEvent(IdeaDetailEvent.Approve)
        assertTrue("approve p $VERSION" in repository.calls)

        repository.failure = AppError.Conflict("alt")
        viewModel.onEvent(IdeaDetailEvent.StartReject)
        viewModel.onEvent(IdeaDetailEvent.RejectReasonChanged("nein"))
        viewModel.onEvent(IdeaDetailEvent.ConfirmReject)

        assertTrue("reject p $VERSION nein" in repository.calls)
        assertTrue(viewModel.state.value.isStale)
        assertNull(viewModel.state.value.rejecting)
        viewModel.onEvent(IdeaDetailEvent.DismissDialog)
    }

    @Test
    fun `REQ-LEIS-005 detail vote updates the idea`() {
        sessions.setCurrent(childSession)
        val viewModel = detail("a")

        viewModel.onEvent(IdeaDetailEvent.ToggleVote)

        assertEquals(
            listOf("x", "c-1"),
            viewModel.state.value.detail
                ?.idea
                ?.voterIds,
        )
    }

    @Test
    fun `REQ-LEIS-001 a child creates an idea, chips toggle off again`() {
        sessions.setCurrent(childSession)
        val viewModel = edit(null)
        viewModel.onEvent(IdeaEditEvent.TitleChanged("Eis"))
        viewModel.onEvent(IdeaEditEvent.EmojiChanged("🍦"))
        viewModel.onEvent(IdeaEditEvent.NoteChanged("lecker"))
        viewModel.onEvent(IdeaEditEvent.SettingChanged(IdeaSetting.INDOOR))
        viewModel.onEvent(IdeaEditEvent.SettingChanged(IdeaSetting.INDOOR))
        viewModel.onEvent(IdeaEditEvent.CostChanged(IdeaCost.LOW))
        viewModel.onEvent(IdeaEditEvent.DurationChanged(IdeaDuration.SHORT))
        assertTrue(viewModel.state.value.isChild)

        viewModel.onEvent(IdeaEditEvent.Save)

        assertTrue(viewModel.state.value.isSaved)
        assertNull(repository.savedDraft?.setting)
        assertEquals(IdeaCost.LOW, repository.savedDraft?.cost)
        assertEquals(1, sync.requested)
    }

    @Test
    fun `REQ-LEIS-001 an invalid link is not saved`() {
        val viewModel = edit(null)
        viewModel.onEvent(IdeaEditEvent.TitleChanged("Eis"))
        viewModel.onEvent(IdeaEditEvent.EmojiChanged("🍦"))
        viewModel.onEvent(IdeaEditEvent.LinkChanged("ftp://x"))

        viewModel.onEvent(IdeaEditEvent.Save)

        assertEquals(false, viewModel.state.value.canSave)
        assertEquals(emptyList(), repository.calls)
    }

    @Test
    fun `REQ-LEIS-003 editing a rejected idea updates it`() {
        sessions.setCurrent(childSession)
        repository.ideas = listOf(idea("r", status = IdeaStatus.REJECTED))
        val viewModel = edit("r")
        assertTrue(viewModel.state.value.wasRejected)

        viewModel.onEvent(IdeaEditEvent.Save)

        assertTrue("update r" in repository.calls)
    }

    @Test
    fun `REQ-LEIS-003 a failed load never creates a second idea`() {
        repository.listFailure = AppError.Network
        val viewModel = edit("a")
        viewModel.onEvent(IdeaEditEvent.TitleChanged("Eis"))
        viewModel.onEvent(IdeaEditEvent.EmojiChanged("🍦"))

        viewModel.onEvent(IdeaEditEvent.Save)
        assertNotNull(viewModel.state.value.loadError)
        assertEquals(listOf("get a"), repository.calls)
        repository.listFailure = null
        viewModel.onEvent(IdeaEditEvent.Retry)

        assertNull(viewModel.state.value.loadError)
    }

    @Test
    fun `REQ-LEIS-001 server validation keeps the form open`() {
        val viewModel = edit("a")
        repository.failure = AppError.Validation("Ungültiger Link")

        viewModel.onEvent(IdeaEditEvent.Save)

        assertEquals(AppError.Validation("Ungültiger Link"), viewModel.state.value.error)
        assertEquals(false, viewModel.state.value.isSaved)
    }

    @Test
    fun `REQ-LEIS-006 badge counts pending ideas for parents only`() =
        runTest {
            val statuses = mapOf("a" to IdeaStatus.PENDING, "b" to IdeaStatus.PENDING, "c" to IdeaStatus.APPROVED)
            val store = InMemoryIdeaNoticeStore("p-1" to IdeaSnapshot(statuses, noon))
            val badge = PendingIdeasBadge(store, sessions)
            assertEquals(2, badge.count.first())

            sessions.setCurrent(childSession)
            assertEquals(0, badge.count.first())
            sessions.setCurrent(parentSession.copy(memberId = "p-2"))
            assertEquals(0, badge.count.first())
        }

    @Test
    fun `REQ-LEIS-005 a load started before a vote does not undo it`() {
        sessions.setCurrent(childSession)
        val viewModel = list()
        val gate = CompletableDeferred<Unit>()
        repository.listGate = gate
        viewModel.onEvent(IdeaListEvent.Refresh)

        viewModel.onEvent(IdeaListEvent.ToggleVote(repository.ideas.first { it.id == "b" }))
        gate.complete(Unit)

        val voted =
            viewModel.state.value.board
                ?.ideas
                ?.first { it.id == "b" }
        assertEquals(listOf("c-1"), voted?.voterIds)
        assertEquals(false, viewModel.state.value.isLoading)
    }

    @Test
    fun `REQ-LEIS-002 an approved idea stops waiting even if the reload fails`() {
        val viewModel = list()
        repository.listFailure = AppError.Network

        viewModel.onEvent(IdeaListEvent.Approve(pending))

        assertEquals(
            emptyList(),
            viewModel.state.value.sections
                ?.pending,
        )
    }

    @Test
    fun `REQ-LEIS-002 the detail page shows the decision even if the reload fails`() {
        val viewModel = detail("p")
        repository.listFailure = AppError.Network

        viewModel.onEvent(IdeaDetailEvent.Approve)

        assertEquals(
            IdeaStatus.APPROVED,
            viewModel.state.value.detail
                ?.idea
                ?.status,
        )
    }

    @Test
    fun `REQ-LEIS-006 deleting updates the badge through a sync`() {
        val viewModel = detail("p")

        viewModel.onEvent(IdeaDetailEvent.ConfirmDelete)

        assertEquals(1, sync.requested)
    }

    @Test
    fun `REQ-LEIS-001 limits never cut an emoji in half`() {
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC66"
        val viewModel = edit(null)

        viewModel.onEvent(IdeaEditEvent.EmojiChanged(family + family))
        viewModel.onEvent(IdeaEditEvent.TitleChanged("a".repeat(39) + "\uD83C\uDF66"))

        assertEquals(family, viewModel.state.value.draft.emoji)
        assertEquals("a".repeat(39), viewModel.state.value.draft.title)
    }

    @Test
    fun `REQ-LEIS-004 a failed reload keeps the dates and says so`() {
        activities.activities = listOf(activity("x", ideaId = "a"))
        val viewModel = detail("a")
        activities.listFailure = AppError.Server

        viewModel.onEvent(IdeaDetailEvent.Refresh)

        val detail = viewModel.state.value.detail
        assertEquals(listOf(activity("x", ideaId = "a")), detail?.activities)
        assertEquals(AppError.Server, detail?.activitiesError)
    }
}
