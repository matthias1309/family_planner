package de.familyplanner.android.feature.calendar.domain

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.feature.calendar.fakes.FakeCalendarRepository
import de.familyplanner.android.feature.calendar.fakes.FakeMemberDirectory
import de.familyplanner.android.feature.calendar.fakes.InMemoryCalendarCache
import de.familyplanner.android.feature.calendar.fakes.clock
import de.familyplanner.android.feature.calendar.fakes.entry
import de.familyplanner.android.feature.calendar.fakes.family
import de.familyplanner.android.feature.calendar.fakes.parentSession
import de.familyplanner.android.feature.calendar.fakes.snapshot
import de.familyplanner.android.feature.calendar.fakes.today
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class UseCasesTest {
    private val repository = FakeCalendarRepository(listOf(entry("e-1")))
    private val cache = InMemoryCalendarCache()
    private val sessions = InMemorySessionStore(parentSession)
    private val members = FakeMemberDirectory()
    private val load = LoadCalendarUseCase(repository, members, cache, sessions, clock)
    private val loadEntry = LoadEntryUseCase(repository, members, cache, sessions)

    @Test
    fun `REQ-CAL-004 a fresh calendar is stored`() =
        runTest {
            val result = load()

            assertIs<CalendarLoad.Fresh>(result)
            assertEquals("p-1" to result.snapshot, cache.stored)
            assertEquals(listOf("list 2026-12-01 2027-11-30"), repository.calls)
        }

    @Test
    fun `REQ-CAL-004 shows the stored calendar when the server is unreachable`() =
        runTest {
            cache.stored = "p-1" to snapshot(entry("old"))
            repository.readFailure = AppError.Network

            val result = load()

            assertEquals(CalendarLoad.Cached(snapshot(entry("old")), AppError.Network), result)
        }

    @Test
    fun `REQ-CAL-004 does not show the stored calendar of another member`() =
        runTest {
            cache.stored = "c-1" to snapshot(entry("old"))
            repository.readFailure = AppError.Network

            assertEquals(CalendarLoad.Failed(AppError.Network), load())
            assertNull(load.stored())
        }

    @Test
    fun `REQ-CAL-004 a rejected session shows nothing`() =
        runTest {
            cache.stored = "p-1" to snapshot(entry("old"))
            repository.readFailure = AppError.Unauthorized

            assertEquals(CalendarLoad.Failed(AppError.Unauthorized), load())
            assertNull(cache.stored)
        }

    @Test
    fun `REQ-CAL-004 names are stored and survive a failing member list`() =
        runTest {
            load()
            members.result = ApiResult.Failure(AppError.Server)

            val result = load()

            assertEquals(family, (result as CalendarLoad.Fresh).snapshot.members)
        }

    @Test
    fun `REQ-CAL-004 an entry can be read from the stored calendar`() =
        runTest {
            cache.stored = "p-1" to snapshot(entry("e-1"))
            repository.readFailure = AppError.Network

            assertEquals(ApiResult.Success(EntryDetail(entry("e-1"), family, isOffline = true)), loadEntry("e-1"))
            assertEquals(ApiResult.Failure(AppError.Network), loadEntry("unknown"))
        }

    @Test
    fun `REQ-CAL-002 an invalid entry is not sent`() =
        runTest {
            val result = SaveEntryUseCase(repository)(EntryDraft(schedule = ScheduleDraft(today)))

            assertIs<ApiResult.Failure>(result)
            assertEquals(emptyList(), repository.calls)
        }

    @Test
    fun `REQ-CAL-002 saving trims and creates or updates`() =
        runTest {
            val draft = EntryDraft(title = " Oma ", schedule = ScheduleDraft(today, participantIds = listOf("p-1")))

            SaveEntryUseCase(repository)(draft)
            SaveEntryUseCase(repository)(draft.copy(entryId = "e-1"))

            assertEquals(listOf("create", "update e-1"), repository.calls)
            assertEquals("Oma", repository.savedDraft?.title)
        }

    @Test
    fun `REQ-CAL-002 a deleted entry leaves the stored calendar`() =
        runTest {
            cache.stored = "p-1" to snapshot(entry("e-1"), entry("e-2"))

            DeleteEntryUseCase(repository, cache, sessions)("e-1")

            assertEquals(snapshot(entry("e-2")), cache.stored?.second)
        }

    @Test
    fun `REQ-CAL-002 an entry that is already gone leaves the stored calendar too`() =
        runTest {
            cache.stored = "p-1" to snapshot(entry("e-1"))
            repository.failure = AppError.NotFound

            DeleteEntryUseCase(repository, cache, sessions)("e-1")

            assertEquals(emptyList(), cache.stored?.second?.entries)
        }
}
