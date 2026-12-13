package de.familyplanner.android.feature.leisure.domain.diary

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.testing.InMemorySessionStore
import de.familyplanner.android.feature.leisure.domain.activity.notice.SyncActivityNoticesUseCase
import de.familyplanner.android.feature.leisure.fakes.FakeActivityNotifier
import de.familyplanner.android.feature.leisure.fakes.FakeActivityRepository
import de.familyplanner.android.feature.leisure.fakes.FakeDiaryRepository
import de.familyplanner.android.feature.leisure.fakes.FakeMemberDirectory
import de.familyplanner.android.feature.leisure.fakes.InMemoryActivityNoticeStore
import de.familyplanner.android.feature.leisure.fakes.activity
import de.familyplanner.android.feature.leisure.fakes.clock
import de.familyplanner.android.feature.leisure.fakes.diaryEntry
import de.familyplanner.android.feature.leisure.fakes.memberNames
import de.familyplanner.android.feature.leisure.fakes.parentSession
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiaryUseCasesTest {
    private val diary = FakeDiaryRepository(listOf(diaryEntry("d")))
    private val activities = FakeActivityRepository(listOf(activity("x"))).apply { due = listOf(activity("x")) }
    private val members = FakeMemberDirectory()
    private val store = InMemoryActivityNoticeStore()
    private val sync =
        SyncActivityNoticesUseCase(
            InMemorySessionStore(parentSession),
            activities,
            store,
            FakeActivityNotifier(),
            diary,
            clock,
        )

    private suspend fun load(isParent: Boolean) = LoadDiaryUseCase(diary, activities, members)(isParent)

    private fun isCompletedInStore() =
        store.stored
            ?.second
            ?.activities
            ?.get("x")
            ?.isCompleted

    @Test
    fun `REQ-LEIS-020 parents see the diary with due activities`() =
        runTest {
            val board = assertIs<ApiResult.Success<DiaryBoard>>(load(isParent = true)).data

            assertEquals(diary.entries, board.entries)
            assertEquals(activities.due, board.due)
            assertEquals(memberNames.toList(), board.members)
            assertNull(board.dueError)
        }

    @Test
    fun `REQ-LEIS-020 children do not load due activities`() =
        runTest {
            val board = assertIs<ApiResult.Success<DiaryBoard>>(load(isParent = false)).data

            assertEquals(emptyList(), board.due)
            assertFalse("due" in activities.calls)
        }

    @Test
    fun `REQ-LEIS-020 a failing due list keeps the diary`() =
        runTest {
            activities.dueFailure = AppError.Server

            val board = assertIs<ApiResult.Success<DiaryBoard>>(load(isParent = true)).data

            assertEquals(diary.entries, board.entries)
            assertEquals(AppError.Server, board.dueError)
        }

    @Test
    fun `REQ-LEIS-023 without members the diary still loads, without the diary it fails`() =
        runTest {
            members.result = ApiResult.Failure(AppError.Network)
            assertEquals(emptyList(), assertIs<ApiResult.Success<DiaryBoard>>(load(isParent = true)).data.members)

            diary.listFailure = AppError.Network
            assertEquals(ApiResult.Failure(AppError.Network), load(isParent = true))
        }

    @Test
    fun `REQ-LEIS-023 an entry comes with the names`() =
        runTest {
            val detail = LoadDiaryEntryUseCase(diary, members)("d")

            assertEquals(ApiResult.Success(DiaryEntryDetail(diary.entries.single(), memberNames)), detail)
        }

    @Test
    fun `REQ-LEIS-020 completing records the date as completed`() =
        runTest {
            sync()

            val result = CompleteActivityUseCase(diary, sync)("x", listOf("p-1"))

            assertTrue(result is ApiResult.Success)
            assertEquals(true, isCompletedInStore())
        }

    @Test
    fun `REQ-LEIS-020 a failed or invalid completion records nothing`() =
        runTest {
            sync()
            val complete = CompleteActivityUseCase(diary, sync)

            assertIs<ApiResult.Failure>(complete("x", emptyList()))
            assertFalse(diary.calls.any { it.startsWith("complete") })
            diary.failure = AppError.Conflict("Schon erledigt")
            assertIs<ApiResult.Failure>(complete("x", listOf("p-1")))

            assertEquals(false, isCompletedInStore())
        }

    @Test
    fun `REQ-LEIS-021 a blank comment is sent as none and text is trimmed`() =
        runTest {
            val rate = RateDiaryEntryUseCase(diary)

            rate("d", Mood.LOVED, "  ")
            rate("d", Mood.LIKED, " Schön ")

            assertEquals(listOf("rate d LOVED null", "rate d LIKED Schön"), diary.calls)
        }

    @Test
    fun `REQ-LEIS-021 rating without a mood does not reach the server`() =
        runTest {
            val result = RateDiaryEntryUseCase(diary)("d", null, "")

            assertIs<AppError.Validation>(assertIs<ApiResult.Failure>(result).error)
            assertEquals(emptyList(), diary.calls)
        }

    @Test
    fun `REQ-LEIS-020 deleting uses the entry`() =
        runTest {
            DeleteDiaryEntryUseCase(diary)("d")

            assertEquals(listOf("delete d"), diary.calls)
        }
}
