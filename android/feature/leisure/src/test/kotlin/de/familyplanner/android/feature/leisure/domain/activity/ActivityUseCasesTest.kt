package de.familyplanner.android.feature.leisure.domain.activity

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.leisure.domain.LoadIdeaBoardUseCase
import de.familyplanner.android.feature.leisure.domain.LoadIdeaUseCase
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivitySnapshot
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
import de.familyplanner.android.feature.leisure.fakes.nextWeek
import de.familyplanner.android.feature.leisure.fakes.parentSession
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ActivityUseCasesTest {
    private val repository = FakeActivityRepository()
    private val store = InMemoryActivityNoticeStore("p-1" to ActivitySnapshot(emptyMap()))
    private val sync =
        SyncActivityNoticesUseCase(
            InMemorySessionStore(parentSession),
            repository,
            store,
            FakeActivityNotifier(),
            FakeDiaryRepository(),
            clock,
        )
    private val draft = ScheduleDraft(nextWeek, hasStartTime = true, participantIds = listOf("p-1"))

    private fun known() =
        store.stored
            ?.second
            ?.activities
            .orEmpty()

    @Test
    fun `REQ-LEIS-010 planning is sent and remembered`() =
        runTest {
            val result = PlanActivityUseCase(repository, sync)("i-1", draft)

            assertIs<ApiResult.Success<Activity>>(result)
            assertEquals(listOf("plan i-1"), repository.calls)
            assertNotNull(known()["new"])
        }

    @Test
    fun `REQ-LEIS-010 an invalid date is not sent`() =
        runTest {
            val invalid = draft.copy(participantIds = emptyList())

            assertIs<ApiResult.Failure>(PlanActivityUseCase(repository, sync)("i-1", invalid))
            assertIs<ApiResult.Failure>(RescheduleActivityUseCase(repository, sync)("x", invalid))
            assertEquals(emptyList(), repository.calls)
        }

    @Test
    fun `REQ-LEIS-011 moving and cancelling record the own change`() =
        runTest {
            RescheduleActivityUseCase(repository, sync)("x", draft)
            assertEquals(nextWeek, known()["x"]?.schedule?.startDate)

            CancelActivityUseCase(repository, sync)("x")
            assertNull(known()["x"])
        }

    @Test
    fun `a failed change is not recorded`() =
        runTest {
            repository.failure = AppError.Network

            PlanActivityUseCase(repository, sync)("i-1", draft)

            assertEquals(emptyMap(), known())
        }

    @Test
    fun `REQ-LEIS-004 ideas carry their next date`() =
        runTest {
            val ideas = FakeIdeaRepository(listOf(idea("i-1")))
            repository.activities = listOf(activity("x"))

            val board = LoadIdeaBoardUseCase(ideas, FakeMemberDirectory(), repository)()
            val detail = LoadIdeaUseCase(ideas, FakeMemberDirectory(), repository)("i-1")

            assertEquals(mapOf("i-1" to activity("x")), (board as ApiResult.Success).data.nextActivities)
            assertEquals(listOf(activity("x")), (detail as ApiResult.Success).data.activities)
        }

    @Test
    fun `without activities the ideas stay usable`() =
        runTest {
            repository.listFailure = AppError.Server
            val ideas = FakeIdeaRepository(listOf(idea("i-1")))

            val board = LoadIdeaBoardUseCase(ideas, FakeMemberDirectory(), repository)()

            assertEquals(1, (board as ApiResult.Success).data.ideas.size)
            assertEquals(emptyMap(), board.data.nextActivities)
        }
}
