package de.familyplanner.android.feature.leisure.domain.activity

import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivityNoticeKind
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivitySnapshot
import de.familyplanner.android.feature.leisure.domain.activity.notice.SyncActivityNoticesUseCase
import de.familyplanner.android.feature.leisure.domain.notice.IdeaSyncOutcome
import de.familyplanner.android.feature.leisure.fakes.FakeActivityNotifier
import de.familyplanner.android.feature.leisure.fakes.FakeActivityRepository
import de.familyplanner.android.feature.leisure.fakes.FakeDiaryRepository
import de.familyplanner.android.feature.leisure.fakes.InMemoryActivityNoticeStore
import de.familyplanner.android.feature.leisure.fakes.activity
import de.familyplanner.android.feature.leisure.fakes.clock
import de.familyplanner.android.feature.leisure.fakes.diaryEntry
import de.familyplanner.android.feature.leisure.fakes.nextWeek
import de.familyplanner.android.feature.leisure.fakes.parentSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SyncActivityNoticesUseCaseTest {
    private val repository = FakeActivityRepository(listOf(activity("x")))
    private val store = InMemoryActivityNoticeStore()
    private val notifier = FakeActivityNotifier()
    private val sessions = InMemorySessionStore(parentSession)
    private val diary = FakeDiaryRepository()
    private val sync = SyncActivityNoticesUseCase(sessions, repository, store, notifier, diary, clock)

    private val draft = ScheduleDraft(nextWeek, participantIds = listOf("p-1"))

    private fun kinds() = notifier.notices.map { it.kind }

    @Test
    fun `REQ-LEIS-011 the second run reports what changed`() =
        runTest {
            sync()
            repository.activities = listOf(activity("x", status = ActivityStatus.CANCELLED), activity("y"))

            assertEquals(IdeaSyncOutcome.SYNCED, sync())

            assertEquals(listOf(ActivityNoticeKind.CANCELLED, ActivityNoticeKind.PLANNED), kinds())
            assertEquals(
                setOf("y"),
                store.stored
                    ?.second
                    ?.activities
                    ?.keys,
            )
        }

    @Test
    fun `REQ-LEIS-011 an unreachable server keeps the state`() =
        runTest {
            sync()
            val before = store.stored
            repository.listFailure = AppError.Network

            assertEquals(IdeaSyncOutcome.UNREACHABLE, sync())
            assertEquals(before, store.stored)
        }

    @Test
    fun `signing out clears the state`() =
        runTest {
            sync()
            repository.listFailure = AppError.Unauthorized
            assertEquals(IdeaSyncOutcome.SIGNED_OUT, sync())
            assertNull(store.stored)

            sessions.setCurrent(null)
            assertEquals(IdeaSyncOutcome.SIGNED_OUT, sync())
        }

    @Test
    fun `REQ-LEIS-011 own changes are not reported`() =
        runTest {
            sync()
            val mine = activity("new")
            val cancelled = activity("x", status = ActivityStatus.CANCELLED)

            sync.recordOwn(mine)
            sync.recordOwn(cancelled)
            repository.activities = listOf(cancelled, mine)
            sync()

            assertEquals(emptyList(), kinds())
        }

    @Test
    fun `without a baseline own changes are not recorded`() =
        runTest {
            sync.recordOwn(activity("new"))
            assertNull(store.stored)

            store.stored = "p-1" to ActivitySnapshot(emptyMap())
            sync.recordOwn(activity("new"))
            assertNotNull(
                store.stored
                    ?.second
                    ?.activities
                    ?.get("new"),
            )
        }

    @Test
    fun `REQ-LEIS-011 leaving the screen during a sync still records the own change`() =
        runTest {
            sync()
            val gate = CompletableDeferred<Unit>()
            repository.listGate = gate
            val running = launch { sync() }
            runCurrent()
            val saving = launch { PlanActivityUseCase(repository, sync)("i-1", draft) }
            runCurrent()

            saving.cancel()
            gate.complete(Unit)
            running.join()
            saving.join()

            assertNotNull(
                store.stored
                    ?.second
                    ?.activities
                    ?.get("new"),
            )
        }

    // Der Termin „x“ (nächste Woche) verschwindet: erledigt und die Idee danach gelöscht, oder abgesagt.
    private suspend fun vanishX() {
        sync()
        repository.activities = emptyList()
    }

    @Test
    fun `REQ-LEIS-020 the diary is only read when a date vanished`() =
        runTest {
            sync()
            sync()
            assertEquals(emptyList(), diary.calls)

            repository.activities = emptyList()
            sync()

            assertEquals(listOf("list"), diary.calls)
            assertEquals(listOf(ActivityNoticeKind.CANCELLED), kinds())
        }

    @Test
    fun `REQ-LEIS-020 a date with a diary entry of a deleted idea is not reported`() =
        runTest {
            vanishX()
            diary.entries = listOf(diaryEntry("d", day = nextWeek, activityId = null, ideaId = null))

            assertEquals(IdeaSyncOutcome.SYNCED, sync())

            assertEquals(emptyList(), kinds())
        }

    @Test
    fun `REQ-LEIS-020 an unreadable diary postpones the run`() =
        runTest {
            vanishX()
            val before = store.stored
            diary.listFailure = AppError.Network

            assertEquals(IdeaSyncOutcome.UNREACHABLE, sync())
            assertEquals(before, store.stored)
            assertEquals(emptyList(), kinds())

            diary.listFailure = null
            diary.entries = listOf(diaryEntry("d", day = nextWeek, activityId = null, ideaId = null))
            assertEquals(IdeaSyncOutcome.SYNCED, sync())
            assertEquals(emptyList(), kinds())
        }

    @Test
    fun `REQ-LEIS-020 a rejected token while reading the diary signs out`() =
        runTest {
            vanishX()
            diary.listFailure = AppError.Unauthorized

            assertEquals(IdeaSyncOutcome.SIGNED_OUT, sync())
            assertNull(store.stored)
        }

    @Test
    fun `REQ-LEIS-020 a date completed on this device is remembered`() =
        runTest {
            sync()

            sync.recordCompleted("x")
            repository.activities = emptyList()
            sync()

            assertEquals(emptyList(), kinds())
            assertEquals(emptyList(), diary.calls)
        }
}
