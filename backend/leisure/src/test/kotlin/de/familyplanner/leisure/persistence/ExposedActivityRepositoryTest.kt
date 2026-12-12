package de.familyplanner.leisure.persistence

import de.familyplanner.core.events.DomainEvent
import de.familyplanner.core.events.DomainEventDispatcher
import de.familyplanner.core.events.ScheduledEntryPublished
import de.familyplanner.core.events.ScheduledEntryWithdrawn
import de.familyplanner.core.fakes.MutableClock
import de.familyplanner.core.fakes.aMember
import de.familyplanner.core.member.ExposedMemberRepository
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.Role
import de.familyplanner.core.persistence.DatabaseFactory
import de.familyplanner.core.persistence.dbQuery
import de.familyplanner.core.time.schedule
import de.familyplanner.leisure.activity.ActivityChange
import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.activity.ActivityPlan
import de.familyplanner.leisure.activity.ActivityStatus
import de.familyplanner.leisure.activity.PlanOutcome
import de.familyplanner.leisure.idea.Idea
import de.familyplanner.leisure.idea.IdeaDeletion
import de.familyplanner.leisure.idea.IdeaId
import de.familyplanner.leisure.idea.IdeaInput
import de.familyplanner.leisure.idea.IdeaStatus
import kotlinx.coroutines.test.runTest
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDate
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val NOW: Instant = Instant.parse("2026-12-14T10:00:00Z")
private val TODAY: LocalDate = LocalDate.parse("2026-12-14")

class ExposedActivityRepositoryTest {
    @TempDir
    lateinit var dir: Path

    private lateinit var db: Database
    private lateinit var activities: ExposedActivityRepository
    private lateinit var ideas: ExposedIdeaRepository
    private lateinit var dispatcher: DomainEventDispatcher
    private val delivered = mutableListOf<DomainEvent>()

    @BeforeTest
    fun setUp() {
        db = DatabaseFactory.create(dir.resolve("t.db"), MutableClock(NOW))
        activities = ExposedActivityRepository(db)
        ideas = ExposedIdeaRepository(db)
        dispatcher = DomainEventDispatcher(db)
        dispatcher.subscribe("test") { stored -> stored.event?.let(delivered::add) }
    }

    private suspend fun member(name: String): MemberId = ExposedMemberRepository(db).create(aMember(name = name, role = Role.PARENT)).id

    private suspend fun idea(
        author: MemberId,
        status: IdeaStatus = IdeaStatus.APPROVED,
    ): IdeaId {
        val id = IdeaId("idea-${status.name}")
        ideas.create(
            Idea(id, "Zoo", "🦒", null, null, null, null, null, status, null, author, emptyList(), NOW, NOW, null),
        )
        return id
    }

    private fun plan(
        date: String,
        who: List<MemberId>,
        end: String? = null,
    ) = ActivityPlan(schedule(date, null, end, null), who)

    private suspend fun events(): List<DomainEvent> {
        dispatcher.dispatchPending()
        return delivered.toList()
    }

    @Test
    fun `REQ-LEIS-010 planning stores the activity with participants and records one event`() =
        runTest {
            val parent = member("Mama")
            val second = member("Papa")
            val idea = idea(parent)

            val outcome = activities.plan(ActivityId("a"), idea, plan("2026-12-19", listOf(second, parent)), parent, NOW)

            val activity = assertIs<PlanOutcome.Planned>(outcome).activity
            assertEquals(activity, activities.findById(ActivityId("a")))
            assertEquals(listOf(second, parent), activity.participantIds)
            assertEquals("Zoo" to "🦒", activity.ideaTitle to activity.ideaEmoji)
            val published = assertIs<ScheduledEntryPublished>(events().single())
            assertEquals("a", published.sourceId)
            assertEquals("2026-12-19", published.startDate)
        }

    @Test
    fun `REQ-LEIS-010 unknown or unapproved ideas cannot be planned and record nothing`() =
        runTest {
            val parent = member("Mama")
            val pending = idea(parent, IdeaStatus.PENDING)

            assertEquals(
                PlanOutcome.IdeaNotApproved,
                activities.plan(ActivityId("a"), pending, plan("2026-12-19", listOf(parent)), parent, NOW),
            )
            assertEquals(
                PlanOutcome.IdeaNotFound,
                activities.plan(ActivityId("b"), IdeaId("missing"), plan("2026-12-19", listOf(parent)), parent, NOW),
            )
            assertTrue(events().isEmpty())
            assertNull(activities.findById(ActivityId("a")))
        }

    @Test
    fun `REQ-LEIS-011 only planned activities are moved or cancelled`() =
        runTest {
            val parent = member("Mama")
            activities.plan(ActivityId("a"), idea(parent), plan("2026-12-19", listOf(parent)), parent, NOW)

            assertEquals(ActivityChange.CHANGED, activities.reschedule(ActivityId("a"), plan("2026-12-20", listOf(parent)), NOW))
            assertEquals(ActivityChange.CHANGED, activities.cancel(ActivityId("a"), NOW))
            assertEquals(ActivityChange.WRONG_STATE, activities.cancel(ActivityId("a"), NOW))
            assertEquals(ActivityChange.WRONG_STATE, activities.reschedule(ActivityId("a"), plan("2026-12-21", listOf(parent)), NOW))
            assertEquals(ActivityChange.NOT_FOUND, activities.cancel(ActivityId("missing"), NOW))

            val stored = assertNotNull(activities.findById(ActivityId("a")))
            assertEquals(ActivityStatus.CANCELLED, stored.status)
            assertEquals(LocalDate.parse("2026-12-20"), stored.schedule.startDate)
            assertEquals(NOW, stored.cancelledAt)
            assertEquals(3, events().size)
            assertIs<ScheduledEntryWithdrawn>(delivered.last())
        }

    @Test
    fun `REQ-LEIS-011 activities stay listed until their last day`() =
        runTest {
            val parent = member("Mama")
            val idea = idea(parent)
            activities.plan(ActivityId("today"), idea, plan("2026-12-14", listOf(parent)), parent, NOW)
            activities.plan(ActivityId("running"), idea, plan("2026-12-12", listOf(parent), "2026-12-14"), parent, NOW)
            activities.plan(ActivityId("past"), idea, plan("2026-12-13", listOf(parent)), parent, NOW)

            assertEquals(setOf("today", "running"), activities.findFrom(TODAY).map { it.id.value }.toSet())
        }

    @Test
    fun `REQ-LEIS-003 an idea with an upcoming activity is kept`() =
        runTest {
            val parent = member("Mama")
            val idea = idea(parent)
            activities.plan(ActivityId("a"), idea, plan("2026-12-14", listOf(parent)), parent, NOW)

            assertEquals(IdeaDeletion.HAS_UPCOMING, ideas.delete(idea, TODAY, NOW))
            assertNotNull(ideas.findById(idea))
            assertEquals(1, events().size)
        }

    @Test
    fun `REQ-LEIS-003 deleting an idea removes past activities and withdraws the planned ones`() =
        runTest {
            val parent = member("Mama")
            val idea = idea(parent)
            activities.plan(ActivityId("past"), idea, plan("2026-12-13", listOf(parent)), parent, NOW)
            activities.plan(ActivityId("cancelled"), idea, plan("2026-12-20", listOf(parent)), parent, NOW)
            activities.cancel(ActivityId("cancelled"), NOW)
            events()
            delivered.clear()

            assertEquals(IdeaDeletion.DELETED, ideas.delete(idea, TODAY, NOW))

            assertEquals(listOf("past"), events().map { assertIs<ScheduledEntryWithdrawn>(it).sourceId })
            assertEquals(0L, dbQuery(db) { LeisureActivitiesTable.selectAll().count() })
            assertEquals(0L, dbQuery(db) { LeisureActivityParticipantsTable.selectAll().count() })
        }

    @Test
    fun `REQ-CAL-003 editing an idea publishes its planned activities again`() =
        runTest {
            val parent = member("Mama")
            val idea = idea(parent)
            activities.plan(ActivityId("a"), idea, plan("2026-12-19", listOf(parent)), parent, NOW)
            activities.plan(ActivityId("gone"), idea, plan("2026-12-20", listOf(parent)), parent, NOW)
            activities.cancel(ActivityId("gone"), NOW)
            events()
            delivered.clear()

            ideas.updateContent(idea, IdeaInput("Tierpark", "🦁"), NOW)

            val published = assertIs<ScheduledEntryPublished>(events().single())
            assertEquals(Triple("a", "Tierpark", "🦁"), Triple(published.sourceId, published.title, published.emoji))
        }
}
