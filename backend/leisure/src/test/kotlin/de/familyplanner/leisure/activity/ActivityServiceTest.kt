package de.familyplanner.leisure.activity

import de.familyplanner.core.error.AppException
import de.familyplanner.core.events.ScheduledEntryPublished
import de.familyplanner.core.events.ScheduledEntryWithdrawn
import de.familyplanner.leisure.fakes.LeisureFixture
import de.familyplanner.leisure.idea.Actor
import de.familyplanner.leisure.idea.Idea
import de.familyplanner.leisure.idea.IdeaId
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The fixture clock stands on Monday 2026-12-14. */
class ActivityServiceTest {
    private val fixture = LeisureFixture()
    private val service = fixture.activities

    private data class Family(
        val parent: Actor,
        val child: Actor,
        val idea: Idea,
    ) {
        val everyone = listOf(parent.id.value, child.id.value)
    }

    private suspend fun family(): Family {
        val parent = fixture.parent()
        return Family(parent, fixture.child(), fixture.idea(parent, "Zoo", "🦒"))
    }

    private fun Family.input(
        date: String = "2026-12-19",
        time: String? = "14:00",
        end: String? = null,
        who: List<String> = everyone,
    ) = ActivityInput(date, time, end, null, who)

    @Test
    fun `REQ-LEIS-010 parent plans an approved idea for saturday 14 00 with everyone`() =
        runTest {
            val family = family()

            val activity = service.plan(family.parent, family.idea.id, family.input())

            assertEquals(ActivityStatus.PLANNED, activity.status)
            assertEquals(LocalTime.of(14, 0), activity.schedule.startTime)
            assertEquals(setOf(family.parent.id, family.child.id), activity.participantIds.toSet())
            val published = assertIs<ScheduledEntryPublished>(fixture.activityRepository.events.single())
            assertEquals("leisure" to activity.id.value, published.source to published.sourceId)
            assertEquals("leisure.idea" to family.idea.id.value, published.targetType to published.targetId)
            assertEquals("Zoo", published.title)
            assertEquals("14:00", published.startTime)
            assertEquals(1, fixture.dispatches)
        }

    @Test
    fun `REQ-LEIS-010 weekend plan spans saturday to sunday all day`() =
        runTest {
            val family = family()

            val activity = service.plan(family.parent, family.idea.id, family.input(time = null, end = "2026-12-20"))

            assertEquals(LocalDate.of(2026, 12, 20), activity.schedule.lastDate)
            assertNull(activity.schedule.startTime)
        }

    @Test
    fun `REQ-LEIS-010 end date before start date is rejected`() =
        runTest {
            val family = family()

            assertFailsWith<AppException.Validation> {
                service.plan(family.parent, family.idea.id, family.input(end = "2026-12-18"))
            }
            assertTrue(fixture.activityRepository.events.isEmpty())
        }

    @Test
    fun `REQ-LEIS-010 child cannot plan`() =
        runTest {
            val family = family()

            assertFailsWith<AppException.Forbidden> { service.plan(family.child, family.idea.id, family.input()) }
        }

    @Test
    fun `REQ-LEIS-010 pending idea cannot be planned`() =
        runTest {
            val family = family()
            val pending = fixture.idea(family.child)

            assertFailsWith<AppException.Conflict> { service.plan(family.parent, pending.id, family.input()) }
        }

    @Test
    fun `REQ-LEIS-010 unknown idea is not found`() =
        runTest {
            val family = family()

            assertFailsWith<AppException.NotFound> { service.plan(family.parent, IdeaId("missing"), family.input()) }
        }

    @Test
    fun `REQ-LEIS-010 past date may be planned`() =
        runTest {
            val family = family()

            val activity = service.plan(family.parent, family.idea.id, family.input("2026-12-01"))

            assertEquals(LocalDate.of(2026, 12, 1), activity.schedule.startDate)
        }

    @Test
    fun `REQ-LEIS-010 idea may have several upcoming activities`() =
        runTest {
            val family = family()

            service.plan(family.parent, family.idea.id, family.input("2026-12-19"))
            service.plan(family.parent, family.idea.id, family.input("2026-12-26"))

            assertEquals(2, service.list().size)
        }

    @Test
    fun `REQ-LEIS-010 unknown participant is rejected`() =
        runTest {
            val family = family()

            assertFailsWith<AppException.Validation> {
                service.plan(family.parent, family.idea.id, family.input(who = listOf(UUID.randomUUID().toString())))
            }
        }

    @Test
    fun `REQ-LEIS-011 parent moves activity to sunday`() =
        runTest {
            val family = family()
            val activity = service.plan(family.parent, family.idea.id, family.input())

            val moved = service.reschedule(family.parent, activity.id, family.input("2026-12-20", who = listOf(family.child.id.value)))

            assertEquals(LocalDate.of(2026, 12, 20), moved.schedule.startDate)
            assertEquals(listOf(family.child.id), moved.participantIds)
            val published = assertIs<ScheduledEntryPublished>(fixture.activityRepository.events.last())
            assertEquals("2026-12-20", published.startDate)
            assertEquals(2, fixture.dispatches)
        }

    @Test
    fun `REQ-LEIS-011 parent cancels activity and the idea keeps its votes`() =
        runTest {
            val family = family()
            fixture.votes.vote(family.child, family.idea.id)
            val activity = service.plan(family.parent, family.idea.id, family.input())

            val cancelled = service.cancel(family.parent, activity.id)

            assertEquals(ActivityStatus.CANCELLED, cancelled.status)
            assertIs<ScheduledEntryWithdrawn>(fixture.activityRepository.events.last())
            assertEquals(listOf(family.child.id), fixture.ideas.get(family.parent, family.idea.id).voterIds)
        }

    @Test
    fun `REQ-LEIS-011 a cancelled activity cannot be cancelled or moved again`() =
        runTest {
            val family = family()
            val activity = service.plan(family.parent, family.idea.id, family.input())
            service.cancel(family.parent, activity.id)

            assertFailsWith<AppException.Conflict> { service.cancel(family.parent, activity.id) }
            assertFailsWith<AppException.Conflict> { service.reschedule(family.parent, activity.id, family.input()) }
        }

    @Test
    fun `REQ-LEIS-011 child cannot move or cancel and unknown activity is not found`() =
        runTest {
            val family = family()
            val activity = service.plan(family.parent, family.idea.id, family.input())

            assertFailsWith<AppException.Forbidden> { service.cancel(family.child, activity.id) }
            assertFailsWith<AppException.Forbidden> { service.reschedule(family.child, activity.id, family.input()) }
            assertFailsWith<AppException.NotFound> { service.cancel(family.parent, ActivityId("missing")) }
            assertFailsWith<AppException.NotFound> { service.reschedule(family.parent, ActivityId("missing"), family.input()) }
        }

    @Test
    fun `REQ-LEIS-011 list shows upcoming planned and cancelled activities but not past ones`() =
        runTest {
            val family = family()
            val later = service.plan(family.parent, family.idea.id, family.input("2026-12-20"))
            val cancelled = service.plan(family.parent, family.idea.id, family.input("2026-12-19"))
            service.plan(family.parent, family.idea.id, family.input("2026-12-13"))
            val running = service.plan(family.parent, family.idea.id, family.input("2026-12-13", end = "2026-12-14"))
            service.cancel(family.parent, cancelled.id)

            val listed = service.list()

            assertEquals(listOf(running.id, cancelled.id, later.id), listed.map { it.id })
        }

    @Test
    fun `REQ-LEIS-020 a completed activity cannot be moved or cancelled`() =
        runTest {
            val family = family()
            val activity = service.plan(family.parent, family.idea.id, family.input(date = "2026-12-12"))
            fixture.diary.complete(family.parent, activity.id, family.everyone)

            assertFailsWith<AppException.Conflict> { service.cancel(family.parent, activity.id) }
            assertFailsWith<AppException.Conflict> {
                service.reschedule(family.parent, activity.id, family.input())
            }
        }

    @Test
    fun `REQ-LEIS-020 due lists started activities without entry, for parents only`() =
        runTest {
            val family = family()

            suspend fun planned(date: String) = service.plan(family.parent, family.idea.id, family.input(date = date))
            val past = planned("2026-12-12")
            val today = planned("2026-12-14")
            planned("2026-12-15")
            fixture.diary.complete(family.parent, planned("2026-12-13").id, family.everyone)
            service.cancel(family.parent, planned("2026-12-11").id)

            assertEquals(listOf(past.id, today.id), service.due(family.parent).map { it.id })
            assertFailsWith<AppException.Forbidden> { service.due(family.child) }
        }
}
