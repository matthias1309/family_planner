package de.familyplanner.leisure.diary

import de.familyplanner.core.error.AppException
import de.familyplanner.leisure.activity.Activity
import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.activity.ActivityInput
import de.familyplanner.leisure.fakes.LeisureFixture
import de.familyplanner.leisure.idea.Actor
import de.familyplanner.leisure.idea.Idea
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The fixture clock stands on Monday 2026-12-14. */
class DiaryServiceTest {
    private val fixture = LeisureFixture()
    private val service = fixture.diary

    private data class Family(
        val parent: Actor,
        val child: Actor,
        val idea: Idea,
    ) {
        val everyone = listOf(parent.id.value, child.id.value)
    }

    private suspend fun family(): Family {
        val parent = fixture.parent()
        val child = fixture.child()
        val idea = fixture.idea(parent, "Zoo", "🦒")
        fixture.votes.vote(child, idea.id)
        return Family(parent, child, idea)
    }

    private suspend fun Family.plan(
        date: String = "2026-12-12",
        idea: Idea = this.idea,
    ): Activity = fixture.activities.plan(parent, idea.id, ActivityInput(date, null, null, null, everyone))

    private suspend fun Family.completed(date: String = "2026-12-12"): DiaryEntry = service.complete(parent, plan(date).id, everyone)

    @Test
    fun `REQ-LEIS-020 parent completes a past activity, the entry exists and the idea's votes are reset`() =
        runTest {
            val family = family()

            val entry = family.completed()

            assertEquals("Zoo" to "🦒", entry.title to entry.emoji)
            assertEquals(listOf(entry), service.list())
            assertTrue(
                fixture.ideaRepository
                    .findById(family.idea.id)!!
                    .voterIds
                    .isEmpty(),
            )
        }

    @Test
    fun `REQ-LEIS-020 future, repeated, cancelled and unknown activities are rejected`() =
        runTest {
            val family = family()
            val future = family.plan("2026-12-19")
            val cancelled = family.plan("2026-12-13")
            fixture.activities.cancel(family.parent, cancelled.id)
            val done = family.plan()
            service.complete(family.parent, done.id, family.everyone)

            listOf(future.id, cancelled.id, done.id).forEach { id ->
                assertFailsWith<AppException.Conflict> { service.complete(family.parent, id, family.everyone) }
            }
            assertFailsWith<AppException.NotFound> {
                service.complete(family.parent, ActivityId("missing"), family.everyone)
            }
        }

    @Test
    fun `REQ-LEIS-020 children get 403 before invalid participants, parents 400 for none`() =
        runTest {
            val family = family()
            val activity = family.plan()

            assertFailsWith<AppException.Forbidden> { service.complete(family.child, activity.id, emptyList()) }
            assertFailsWith<AppException.Validation> { service.complete(family.parent, activity.id, emptyList()) }
        }

    @Test
    fun `REQ-LEIS-020 participants may differ from the planned ones`() =
        runTest {
            val family = family()

            val entry = service.complete(family.parent, family.plan().id, listOf(family.parent.id.value))

            assertEquals(listOf(family.parent.id), entry.participantIds)
        }

    @Test
    fun `REQ-LEIS-021 every member rates, also who did not take part, and rating again replaces it`() =
        runTest {
            val family = family()
            val other = fixture.child()
            val id = family.completed().id

            service.rate(other, id, Mood.LOVED, "  Die Giraffen! ")
            val rated = service.rate(other, id, Mood.OKAY, " ")

            val rating = rated.ratings.single()
            assertEquals(other.id to Mood.OKAY, rating.memberId to rating.mood)
            assertNull(rating.comment)
            assertEquals(rated, service.get(id))
        }

    @Test
    fun `REQ-LEIS-021 a too long comment is rejected and an unknown entry is 404`() =
        runTest {
            val family = family()
            val id = family.completed().id

            assertFailsWith<AppException.Validation> {
                service.rate(family.child, id, Mood.LIKED, "a".repeat(COMMENT_MAX + 1))
            }
            assertFailsWith<AppException.NotFound> {
                service.rate(family.child, DiaryEntryId("missing"), Mood.LIKED, null)
            }
            assertFailsWith<AppException.NotFound> { service.get(DiaryEntryId("missing")) }
        }

    @Test
    fun `REQ-LEIS-023 entries are listed newest first and stay after their idea is deleted`() =
        runTest {
            val family = family()
            val older = family.completed("2026-12-01")
            val newer = family.completed("2026-12-12")

            fixture.ideas.delete(family.parent, family.idea.id)

            val listed = service.list()
            assertEquals(listOf(newer.id, older.id), listed.map { it.id })
            assertTrue(listed.all { it.ideaId == null && it.activityId == null })
        }

    @Test
    fun `REQ-LEIS-020 parent deletes an entry and the activity is due again, a child cannot`() =
        runTest {
            val family = family()
            val entry = family.completed()

            assertFailsWith<AppException.Forbidden> { service.delete(family.child, entry.id) }
            service.delete(family.parent, entry.id)

            assertEquals(listOf(entry.activityId), fixture.activities.due(family.parent).map { it.id })
            assertFailsWith<AppException.NotFound> { service.delete(family.parent, entry.id) }
        }
}
