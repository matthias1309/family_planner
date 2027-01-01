package de.familyplanner.leisure.idea

import de.familyplanner.core.error.AppException
import de.familyplanner.core.events.ScheduledEntryPublished
import de.familyplanner.core.events.ScheduledEntryWithdrawn
import de.familyplanner.core.member.Actor
import de.familyplanner.leisure.activity.ActivityInput
import de.familyplanner.leisure.fakes.LeisureFixture
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IdeaServiceTest {
    private val fixture = LeisureFixture()
    private val ideas = fixture.ideas
    private val input = IdeaInput("Kletterhalle", "🧗")

    @Test
    fun `REQ-LEIS-001 parent idea is visible to everyone at once`() =
        runTest {
            val parent = fixture.parent()
            val child = fixture.child()

            val created = ideas.create(parent, input.copy(setting = IdeaSetting.INDOOR, cost = IdeaCost.LOW))

            assertEquals(IdeaStatus.APPROVED, created.status)
            assertEquals(parent.id, created.authorId)
            assertEquals(created, ideas.get(child, created.id))
            assertEquals(listOf(created), ideas.list(child))
        }

    @Test
    fun `REQ-LEIS-001 child idea waits for approval and is hidden from siblings`() =
        runTest {
            val child = fixture.child()
            val sibling = fixture.child()

            val created = ideas.create(child, input)

            assertEquals(IdeaStatus.PENDING, created.status)
            assertEquals(listOf(created), ideas.list(child))
            assertTrue(ideas.list(sibling).isEmpty())
            assertFailsWith<AppException.NotFound> { ideas.get(sibling, created.id) }
        }

    @Test
    fun `REQ-LEIS-001 invalid input is rejected and nothing is stored`() =
        runTest {
            val parent = fixture.parent()

            assertFailsWith<AppException.Validation> { ideas.create(parent, input.copy(title = " ")) }

            assertTrue(fixture.ideaRepository.findAll().isEmpty())
        }

    @Test
    fun `REQ-LEIS-003 child edits own rejected idea and it waits again without reason`() =
        runTest {
            val parent = fixture.parent()
            val child = fixture.child()
            val created = ideas.create(child, input)
            fixture.reviews.reject(parent, created.id, created.updatedAt, "Erst im Sommer")

            val updated = ideas.update(child, created.id, input.copy(title = "Freibad"))

            assertEquals("Freibad", updated.title)
            assertEquals(IdeaStatus.PENDING, updated.status)
            assertNull(updated.rejectionReason)
            assertNull(updated.decidedAt)
        }

    @Test
    fun `REQ-LEIS-003 child cannot edit own approved idea`() =
        runTest {
            val parent = fixture.parent()
            val child = fixture.child()
            val created = ideas.create(child, input)
            fixture.reviews.approve(parent, created.id, created.updatedAt)

            assertFailsWith<AppException.Conflict> { ideas.update(child, created.id, input.copy(title = "Neu")) }

            assertEquals("Kletterhalle", ideas.get(child, created.id).title)
        }

    @Test
    fun `REQ-LEIS-003 child cannot edit or delete another approved idea`() =
        runTest {
            val parent = fixture.parent()
            val child = fixture.child()
            val created = fixture.idea(parent)

            assertFailsWith<AppException.Forbidden> { ideas.update(child, created.id, input) }
            assertFailsWith<AppException.Forbidden> { ideas.delete(child, created.id) }
        }

    @Test
    fun `REQ-LEIS-003 pending idea of a sibling is not found for a child`() =
        runTest {
            val author = fixture.child()
            val sibling = fixture.child()
            val created = fixture.idea(author)

            assertFailsWith<AppException.NotFound> { ideas.update(sibling, created.id, input) }
            assertFailsWith<AppException.NotFound> { ideas.delete(sibling, created.id) }
        }

    @Test
    fun `REQ-LEIS-003 parent edits and deletes any idea and status stays`() =
        runTest {
            val parent = fixture.parent()
            val child = fixture.child()
            val created = ideas.create(child, input)

            val updated = ideas.update(parent, created.id, input.copy(note = "Mit Oma"))
            ideas.delete(parent, created.id)

            assertEquals(IdeaStatus.PENDING, updated.status)
            assertEquals("Mit Oma", updated.note)
            assertEquals(child.id, updated.authorId)
            assertFailsWith<AppException.NotFound> { ideas.get(parent, created.id) }
        }

    @Test
    fun `REQ-LEIS-003 author deletes own idea in any status`() =
        runTest {
            val parent = fixture.parent()
            val child = fixture.child()
            val pending = fixture.idea(child)
            val approved = fixture.idea(child).also { fixture.reviews.approve(parent, it.id, it.updatedAt) }
            val rejected = fixture.idea(child).also { fixture.reviews.reject(parent, it.id, it.updatedAt, "Nein") }

            listOf(pending, approved, rejected).forEach { ideas.delete(child, it.id) }

            assertTrue(fixture.ideaRepository.findAll().isEmpty())
        }

    @Test
    fun `REQ-LEIS-004 list sorts by votes and shows voters`() =
        runTest {
            val parent = fixture.parent()
            val child = fixture.child()
            val quiet = fixture.idea(parent)
            val liked = fixture.idea(parent)
            fixture.votes.vote(child, liked.id)

            val list = ideas.list(child)

            assertEquals(listOf(liked.id, quiet.id), list.map { it.id })
            assertEquals(listOf(child.id), list.first().voterIds)
        }

    @Test
    fun `REQ-LEIS-004 parent sees pending ideas of all children, a child the reason of its rejected one`() =
        runTest {
            val parent = fixture.parent()
            val first = fixture.child()
            val second = fixture.child()
            val one = fixture.idea(first)
            val two = fixture.idea(second)

            assertEquals(setOf(one.id, two.id), ideas.list(parent).map { it.id }.toSet())

            fixture.reviews.reject(parent, one.id, one.updatedAt, "Zu teuer")
            assertEquals("Zu teuer", ideas.list(first).single().rejectionReason)
        }

    private suspend fun LeisureFixture.planned(
        parent: Actor,
        date: String,
    ) = idea(parent, "Zoo").also {
        activities.plan(parent, it.id, ActivityInput(date, null, null, null, listOf(parent.id.value)))
    }

    @Test
    fun `REQ-LEIS-003 idea with an activity today cannot be deleted`() =
        runTest {
            val parent = fixture.parent()
            val idea = fixture.planned(parent, "2026-12-14")

            assertFailsWith<AppException.Conflict> { fixture.ideas.delete(parent, idea.id) }
            assertEquals(1, fixture.ideas.list(parent).size)
        }

    @Test
    fun `REQ-LEIS-003 idea can be deleted after its activity was cancelled`() =
        runTest {
            val parent = fixture.parent()
            val idea = fixture.planned(parent, "2026-12-19")
            val activity = fixture.activities.list().single()
            fixture.activities.cancel(parent, activity.id)

            fixture.ideas.delete(parent, idea.id)

            assertTrue(fixture.ideas.list(parent).isEmpty())
        }

    @Test
    fun `REQ-LEIS-003 idea with only past activities is deleted and its entries are withdrawn`() =
        runTest {
            val parent = fixture.parent()
            val idea = fixture.planned(parent, "2026-12-13")
            val dispatchesBefore = fixture.dispatches

            fixture.ideas.delete(parent, idea.id)

            assertIs<ScheduledEntryWithdrawn>(fixture.activityRepository.events.last())
            assertEquals(dispatchesBefore + 1, fixture.dispatches)
        }

    @Test
    fun `REQ-CAL-003 renamed idea republishes its planned activities`() =
        runTest {
            val parent = fixture.parent()
            val idea = fixture.planned(parent, "2026-12-19")

            fixture.ideas.update(parent, idea.id, IdeaInput("Tierpark", "🦁"))

            val published = assertIs<ScheduledEntryPublished>(fixture.activityRepository.events.last())
            assertEquals("Tierpark", published.title)
            assertEquals("🦁", published.emoji)
        }
}
