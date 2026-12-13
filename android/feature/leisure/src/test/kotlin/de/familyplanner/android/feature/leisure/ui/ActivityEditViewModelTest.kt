package de.familyplanner.android.feature.leisure.ui

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.testing.MainDispatcherRule
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.leisure.domain.IdeaDuration
import de.familyplanner.android.feature.leisure.domain.LoadIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.activity.ActivityActions
import de.familyplanner.android.feature.leisure.domain.activity.PlanActivityUseCase
import de.familyplanner.android.feature.leisure.domain.activity.RescheduleActivityUseCase
import de.familyplanner.android.feature.leisure.domain.activity.notice.SyncActivityNoticesUseCase
import de.familyplanner.android.feature.leisure.fakes.FakeActivityNotifier
import de.familyplanner.android.feature.leisure.fakes.FakeActivityRepository
import de.familyplanner.android.feature.leisure.fakes.FakeDiaryRepository
import de.familyplanner.android.feature.leisure.fakes.FakeIdeaRepository
import de.familyplanner.android.feature.leisure.fakes.FakeMemberDirectory
import de.familyplanner.android.feature.leisure.fakes.InMemoryActivityNoticeStore
import de.familyplanner.android.feature.leisure.fakes.activity
import de.familyplanner.android.feature.leisure.fakes.clock
import de.familyplanner.android.feature.leisure.fakes.idea
import de.familyplanner.android.feature.leisure.fakes.memberNames
import de.familyplanner.android.feature.leisure.fakes.nextWeek
import de.familyplanner.android.feature.leisure.fakes.parentSession
import de.familyplanner.android.feature.leisure.fakes.today
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditArgs
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditEvent
import de.familyplanner.android.feature.leisure.ui.activity.ActivityEditViewModel
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ActivityEditViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val ideas = FakeIdeaRepository(listOf(idea("i-1", duration = IdeaDuration.WEEKEND)))
    private val activities = FakeActivityRepository(listOf(activity("x", participantIds = listOf("c-1"))))
    private val members = FakeMemberDirectory()
    private val sync =
        SyncActivityNoticesUseCase(
            InMemorySessionStore(parentSession),
            activities,
            InMemoryActivityNoticeStore(),
            FakeActivityNotifier(),
            FakeDiaryRepository(),
            clock,
        )

    private fun viewModel(activityId: String? = null) =
        ActivityEditViewModel(
            ActivityEditArgs("i-1", activityId),
            LoadIdeaUseCase(ideas, members, activities),
            members,
            ActivityActions(PlanActivityUseCase(activities, sync), RescheduleActivityUseCase(activities, sync)),
            clock,
        )

    @Test
    fun `REQ-LEIS-010 a weekend idea is prefilled saturday to sunday with everyone`() {
        val state = viewModel().state.value

        assertTrue(state.isNew)
        assertEquals(today, state.draft.startDate)
        assertEquals(today.plusDays(1), state.draft.toSchedule().endDate)
        assertEquals(memberNames.keys.toList(), state.draft.participantIds)
    }

    @Test
    fun `REQ-LEIS-010 planning saves the form`() {
        val viewModel = viewModel()
        val changed = ScheduleDraft(nextWeek, participantIds = listOf("p-1"))

        viewModel.onEvent(ActivityEditEvent.ScheduleChanged(changed))
        viewModel.onEvent(ActivityEditEvent.Save)

        assertTrue(viewModel.state.value.isSaved)
        assertEquals(changed, activities.savedDraft)
        assertTrue("plan i-1" in activities.calls)
    }

    @Test
    fun `REQ-LEIS-011 moving starts from the current date`() {
        val viewModel = viewModel("x")

        assertEquals(ScheduleDraft(nextWeek, participantIds = listOf("c-1")), viewModel.state.value.draft)
        viewModel.onEvent(ActivityEditEvent.Save)

        assertTrue("reschedule x" in activities.calls)
    }

    @Test
    fun `invalid input and conflicts are shown`() {
        val viewModel = viewModel()
        viewModel.onEvent(ActivityEditEvent.ScheduleChanged(ScheduleDraft(nextWeek)))
        viewModel.onEvent(ActivityEditEvent.Save)
        assertNotNull(viewModel.state.value.error)
        assertFalse("plan i-1" in activities.calls)

        activities.failure = AppError.Conflict("Nicht freigegeben")
        viewModel.onEvent(ActivityEditEvent.ScheduleChanged(ScheduleDraft(nextWeek, participantIds = listOf("p-1"))))
        viewModel.onEvent(ActivityEditEvent.Save)
        assertEquals(AppError.Conflict("Nicht freigegeben"), viewModel.state.value.error)
    }

    @Test
    fun `a vanished date and load errors lock the form`() {
        assertEquals(AppError.NotFound, viewModel("gone").state.value.loadError)

        members.result = ApiResult.Failure(AppError.Network)
        val viewModel = viewModel()
        assertEquals(AppError.Network, viewModel.state.value.loadError)
        assertFalse(viewModel.state.value.canSave)

        members.result = ApiResult.Success(memberNames)
        viewModel.onEvent(ActivityEditEvent.Retry)
        assertNull(viewModel.state.value.loadError)
    }

    @Test
    fun `dates that cannot be loaded are reported as such, not as missing`() {
        activities.listFailure = AppError.Network

        assertEquals(AppError.Network, viewModel("x").state.value.loadError)
        assertNull(viewModel().state.value.loadError)
    }
}
