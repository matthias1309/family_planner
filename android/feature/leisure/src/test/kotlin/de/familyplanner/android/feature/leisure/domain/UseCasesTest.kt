package de.familyplanner.android.feature.leisure.domain

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.feature.leisure.fakes.FakeActivityRepository
import de.familyplanner.android.feature.leisure.fakes.FakeIdeaRepository
import de.familyplanner.android.feature.leisure.fakes.FakeLeisureSync
import de.familyplanner.android.feature.leisure.fakes.FakeMemberDirectory
import de.familyplanner.android.feature.leisure.fakes.VERSION
import de.familyplanner.android.feature.leisure.fakes.idea
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class UseCasesTest {
    private val repository = FakeIdeaRepository(listOf(idea("i-1")))
    private val sync = FakeLeisureSync()

    @Test
    fun `REQ-LEIS-001 invalid draft is not sent`() =
        runTest {
            val result = SaveIdeaUseCase(repository, sync)(IdeaDraft(title = "", emoji = "x"))

            assertIs<AppError.Validation>((result as ApiResult.Failure).error)
            assertEquals(emptyList(), repository.calls)
            assertEquals(0, sync.requested)
        }

    @Test
    fun `REQ-LEIS-001 saving trims, creates or updates and syncs`() =
        runTest {
            val save = SaveIdeaUseCase(repository, sync)

            save(IdeaDraft(title = " Eis ", emoji = " x ", note = "  ", link = " https://a.de "))
            assertEquals(IdeaDraft(title = "Eis", emoji = "x", link = "https://a.de"), repository.savedDraft)
            save(IdeaDraft(ideaId = "i-1", title = "Eis", emoji = "x"))

            assertEquals(listOf("create", "update i-1"), repository.calls)
            assertEquals(2, sync.requested)
        }

    @Test
    fun `REQ-LEIS-002 approve and reject send the seen version unchanged`() =
        runTest {
            val review = ReviewIdeaUseCase(repository, sync)

            review.approve(idea("i-1"))
            review.reject(idea("i-1"), "  Zu teuer ")

            assertEquals(listOf("approve i-1 $VERSION", "reject i-1 $VERSION Zu teuer"), repository.calls)
            assertEquals(2, sync.requested)
        }

    @Test
    fun `REQ-LEIS-002 blank reason and failed calls do not sync`() =
        runTest {
            val review = ReviewIdeaUseCase(repository, sync)

            review.reject(idea("i-1"), "  ")
            assertEquals(emptyList(), repository.calls)
            repository.failure = AppError.Conflict("alt")
            review.approve(idea("i-1"))

            assertEquals(0, sync.requested)
        }

    @Test
    fun `REQ-LEIS-005 toggle votes and takes the vote back`() =
        runTest {
            val vote = VoteIdeaUseCase(repository)

            vote.toggle(idea("i-1"), "c-1")
            vote.toggle(idea("i-1", voterIds = listOf("c-1")), "c-1")

            assertEquals(listOf("vote i-1", "unvote i-1"), repository.calls)
        }

    @Test
    fun `REQ-LEIS-004 missing member names do not fail the list`() =
        runTest {
            val members = FakeMemberDirectory(ApiResult.Failure(AppError.Network))

            val board = LoadIdeaBoardUseCase(repository, members, FakeActivityRepository())()
            val detail = LoadIdeaUseCase(repository, members, FakeActivityRepository())("i-1")

            assertEquals(emptyMap(), (board as ApiResult.Success).data.names)
            assertEquals("i-1", (detail as ApiResult.Success).data.idea.id)
        }
}
