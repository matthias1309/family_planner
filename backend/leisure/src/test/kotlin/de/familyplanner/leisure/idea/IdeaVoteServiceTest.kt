package de.familyplanner.leisure.idea

import de.familyplanner.core.error.AppException
import de.familyplanner.leisure.fakes.LeisureFixture
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class IdeaVoteServiceTest {
    private val fixture = LeisureFixture()
    private val votes = fixture.votes

    @Test
    fun `REQ-LEIS-005 vote adds the member once, voting twice changes nothing`() =
        runTest {
            val child = fixture.child()
            val idea = fixture.idea(fixture.parent())

            votes.vote(child, idea.id)
            val again = votes.vote(child, idea.id)

            assertEquals(listOf(child.id), again.voterIds)
        }

    @Test
    fun `REQ-LEIS-005 unvote removes the vote, twice is fine`() =
        runTest {
            val child = fixture.child()
            val idea = fixture.idea(fixture.parent())
            votes.vote(child, idea.id)

            votes.unvote(child, idea.id)
            val again = votes.unvote(child, idea.id)

            assertTrue(again.voterIds.isEmpty())
        }

    @Test
    fun `REQ-LEIS-005 pending idea cannot be voted`() =
        runTest {
            val child = fixture.child()
            val idea = fixture.idea(child)

            assertFailsWith<AppException.Conflict> { votes.vote(child, idea.id) }
        }

    @Test
    fun `REQ-LEIS-005 invisible or unknown idea is not found`() =
        runTest {
            val idea = fixture.idea(fixture.child())
            val sibling = fixture.child()

            assertFailsWith<AppException.NotFound> { votes.vote(sibling, idea.id) }
            assertFailsWith<AppException.NotFound> { votes.unvote(sibling, idea.id) }
            assertFailsWith<AppException.NotFound> { votes.vote(sibling, IdeaId("missing")) }
        }

    @Test
    fun `REQ-LEIS-005 voters are listed in vote order`() =
        runTest {
            val parent = fixture.parent()
            val child = fixture.child()
            val idea = fixture.idea(parent)

            votes.vote(child, idea.id)
            val result = votes.vote(parent, idea.id)

            assertEquals(listOf(child.id, parent.id), result.voterIds)
        }
}
