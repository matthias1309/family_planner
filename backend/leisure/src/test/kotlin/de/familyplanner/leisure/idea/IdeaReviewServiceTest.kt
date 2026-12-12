package de.familyplanner.leisure.idea

import de.familyplanner.core.error.AppException
import de.familyplanner.leisure.fakes.LeisureFixture
import kotlinx.coroutines.test.runTest
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IdeaReviewServiceTest {
    private val fixture = LeisureFixture()
    private val reviews = fixture.reviews

    @Test
    fun `REQ-LEIS-002 parent approves and siblings see the idea`() =
        runTest {
            val parent = fixture.parent()
            val sibling = fixture.child()
            val created = fixture.idea(fixture.child())

            val approved = reviews.approve(parent, created.id, created.updatedAt)

            assertEquals(IdeaStatus.APPROVED, approved.status)
            assertNull(approved.rejectionReason)
            assertEquals(listOf(approved), fixture.ideas.list(sibling))
        }

    @Test
    fun `REQ-LEIS-002 parent rejects with reason and only the author sees it`() =
        runTest {
            val parent = fixture.parent()
            val author = fixture.child()
            val sibling = fixture.child()
            val created = fixture.idea(author)

            val rejected = reviews.reject(parent, created.id, created.updatedAt, "  Erst im Sommer ")

            assertEquals(IdeaStatus.REJECTED, rejected.status)
            assertEquals("Erst im Sommer", rejected.rejectionReason)
            assertEquals(listOf(rejected), fixture.ideas.list(author))
            assertTrue(fixture.ideas.list(sibling).isEmpty())
        }

    @Test
    fun `REQ-LEIS-002 child cannot approve or reject, even without a reason`() =
        runTest {
            val child = fixture.child()
            val created = fixture.idea(child)

            assertFailsWith<AppException.Forbidden> { reviews.approve(child, created.id, created.updatedAt) }
            assertFailsWith<AppException.Forbidden> { reviews.reject(child, created.id, created.updatedAt, " ") }
        }

    @Test
    fun `REQ-LEIS-002 reject without or with too long reason is invalid`() =
        runTest {
            val parent = fixture.parent()
            val created = fixture.idea(fixture.child())

            assertFailsWith<AppException.Validation> { reviews.reject(parent, created.id, created.updatedAt, " ") }
            assertFailsWith<AppException.Validation> {
                reviews.reject(
                    parent,
                    created.id,
                    created.updatedAt,
                    "x".repeat(
                        IDEA_REJECTION_REASON_MAX + 1,
                    ),
                )
            }
            assertEquals(IdeaStatus.PENDING, fixture.ideas.get(parent, created.id).status)
        }

    @Test
    fun `REQ-LEIS-002 deciding twice is a conflict`() =
        runTest {
            val parent = fixture.parent()
            val created = fixture.idea(fixture.child())
            reviews.approve(parent, created.id, created.updatedAt)

            assertFailsWith<AppException.Conflict> { reviews.reject(parent, created.id, created.updatedAt, "Doch nicht") }
            assertEquals(IdeaStatus.APPROVED, fixture.ideas.get(parent, created.id).status)
        }

    @Test
    fun `REQ-LEIS-002 unknown idea is not found`() =
        runTest {
            val parent = fixture.parent()

            assertFailsWith<AppException.NotFound> { reviews.approve(parent, IdeaId("missing"), fixture.clock.instant()) }
        }

    @Test
    fun `REQ-LEIS-002 parent cannot decide on a version that was changed in the meantime`() =
        runTest {
            val parent = fixture.parent()
            val child = fixture.child()
            val seen = fixture.idea(child)
            fixture.clock.advance(Duration.ofMinutes(1))
            val changed = fixture.ideas.update(child, seen.id, IdeaInput("Anders", "🎈"))

            assertFailsWith<AppException.Conflict> { reviews.approve(parent, seen.id, seen.updatedAt) }
            assertFailsWith<AppException.Conflict> { reviews.reject(parent, seen.id, seen.updatedAt, "Nein") }

            assertEquals(IdeaStatus.PENDING, fixture.ideas.get(parent, seen.id).status)
            assertEquals(IdeaStatus.APPROVED, reviews.approve(parent, changed.id, changed.updatedAt).status)
        }

    @Test
    fun `REQ-LEIS-006 decision sets decidedAt for the sync of the child`() =
        runTest {
            val parent = fixture.parent()
            val created = fixture.idea(fixture.child())

            val approved = reviews.approve(parent, created.id, created.updatedAt)

            assertEquals(fixture.clock.instant(), approved.decidedAt)
        }
}
