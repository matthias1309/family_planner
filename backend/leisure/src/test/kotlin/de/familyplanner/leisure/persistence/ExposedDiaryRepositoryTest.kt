package de.familyplanner.leisure.persistence

import de.familyplanner.core.fakes.MutableClock
import de.familyplanner.core.fakes.aMember
import de.familyplanner.core.member.ExposedMemberRepository
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.Role
import de.familyplanner.core.persistence.DatabaseFactory
import de.familyplanner.core.persistence.MembersTable
import de.familyplanner.core.persistence.dbQuery
import de.familyplanner.core.time.schedule
import de.familyplanner.leisure.activity.ActivityChange
import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.activity.ActivityPlan
import de.familyplanner.leisure.diary.Completion
import de.familyplanner.leisure.diary.CompletionOutcome
import de.familyplanner.leisure.diary.DiaryEntry
import de.familyplanner.leisure.diary.DiaryEntryId
import de.familyplanner.leisure.diary.DiaryRating
import de.familyplanner.leisure.diary.Mood
import de.familyplanner.leisure.idea.Idea
import de.familyplanner.leisure.idea.IdeaDeletion
import de.familyplanner.leisure.idea.IdeaId
import de.familyplanner.leisure.idea.IdeaStatus
import kotlinx.coroutines.test.runTest
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDate
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val NOW: Instant = Instant.parse("2026-12-14T10:00:00Z")
private val TODAY: LocalDate = LocalDate.parse("2026-12-14")

class ExposedDiaryRepositoryTest {
    @TempDir
    lateinit var dir: Path

    private lateinit var db: Database
    private lateinit var diary: ExposedDiaryRepository
    private lateinit var activities: ExposedActivityRepository
    private lateinit var ideas: ExposedIdeaRepository
    private lateinit var members: ExposedMemberRepository

    @BeforeTest
    fun setUp() {
        db = DatabaseFactory.create(dir.resolve("t.db"), MutableClock(NOW))
        diary = ExposedDiaryRepository(db)
        activities = ExposedActivityRepository(db)
        ideas = ExposedIdeaRepository(db)
        members = ExposedMemberRepository(db)
    }

    private suspend fun member(name: String): MemberId = members.create(aMember(name = name, role = Role.PARENT)).id

    private suspend fun idea(author: MemberId): IdeaId {
        val id = IdeaId("idea")
        ideas.create(
            Idea(id, "Zoo", "🦒", null, null, null, null, null, IdeaStatus.APPROVED, null, author, emptyList(), NOW, NOW, null),
        )
        return id
    }

    private suspend fun plan(
        id: String,
        idea: IdeaId,
        who: MemberId,
        date: String = "2026-12-12",
    ) = activities.plan(ActivityId(id), idea, ActivityPlan(schedule(date, "14:00", null, null), listOf(who)), who, NOW)

    private suspend fun complete(
        activity: String,
        who: List<MemberId>,
        entry: String = "e",
    ) = diary.complete(DiaryEntryId(entry), Completion(ActivityId(activity), who, who.first(), NOW, TODAY))

    private fun entryOf(outcome: CompletionOutcome): DiaryEntry = assertIs<CompletionOutcome.Completed>(outcome).entry

    @Test
    fun `REQ-LEIS-020 completing copies the activity, stores participants and clears the idea's votes`() =
        runTest {
            val parent = member("Mama")
            val second = member("Papa")
            val idea = idea(parent)
            ideas.addVote(idea, parent, NOW)
            plan("a", idea, parent)

            val entry = entryOf(complete("a", listOf(second, parent)))

            assertEquals(entry, diary.findById(DiaryEntryId("e")))
            assertEquals(listOf(second, parent), entry.participantIds)
            assertEquals("Zoo" to "🦒", entry.title to entry.emoji)
            assertEquals(schedule("2026-12-12", "14:00", null, null), entry.schedule)
            assertEquals(idea to ActivityId("a"), entry.ideaId to entry.activityId)
            assertTrue(ideas.findById(idea)!!.voterIds.isEmpty())
            assertEquals(DiaryEntryId("e"), activities.findById(ActivityId("a"))?.diaryEntryId)
        }

    @Test
    fun `REQ-LEIS-020 repeated, future, cancelled and unknown activities are not completed`() =
        runTest {
            val parent = member("Mama")
            val idea = idea(parent)
            plan("done", idea, parent)
            plan("future", idea, parent, "2026-12-15")
            plan("cancelled", idea, parent)
            activities.cancel(ActivityId("cancelled"), NOW)
            complete("done", listOf(parent))

            assertEquals(CompletionOutcome.AlreadyCompleted, complete("done", listOf(parent), "e2"))
            assertEquals(CompletionOutcome.NotYetHappened, complete("future", listOf(parent), "e3"))
            assertEquals(CompletionOutcome.Cancelled, complete("cancelled", listOf(parent), "e4"))
            assertEquals(CompletionOutcome.ActivityNotFound, complete("missing", listOf(parent), "e5"))
            assertEquals(1, diary.findAll().size)
        }

    @Test
    fun `REQ-LEIS-020 a completed activity is locked and not due until the entry is deleted`() =
        runTest {
            val parent = member("Mama")
            val idea = idea(parent)
            plan("a", idea, parent)
            complete("a", listOf(parent))

            assertEquals(ActivityChange.COMPLETED, activities.cancel(ActivityId("a"), NOW))
            assertTrue(activities.findDue(TODAY).isEmpty())

            assertTrue(diary.delete(DiaryEntryId("e")))
            assertFalse(diary.delete(DiaryEntryId("e")))
            assertNull(activities.findById(ActivityId("a"))?.diaryEntryId)
            assertEquals(listOf("a"), activities.findDue(TODAY).map { it.id.value })
        }

    @Test
    fun `REQ-LEIS-003 a completed activity of today no longer blocks deleting the idea`() =
        runTest {
            val parent = member("Mama")
            val idea = idea(parent)
            plan("a", idea, parent, "2026-12-14")
            complete("a", listOf(parent))

            assertEquals(IdeaDeletion.DELETED, ideas.delete(idea, TODAY, NOW))
        }

    @Test
    fun `REQ-LEIS-021 rating twice replaces the first and ratings are ordered by time`() =
        runTest {
            val parent = member("Mama")
            val second = member("Papa")
            plan("a", idea(parent), parent)
            complete("a", listOf(parent))
            val id = DiaryEntryId("e")

            assertTrue(diary.rate(id, DiaryRating(parent, Mood.LOVED, "Toll", NOW)))
            diary.rate(id, DiaryRating(second, Mood.OKAY, null, NOW.plusSeconds(1)))
            diary.rate(id, DiaryRating(parent, Mood.DISLIKED, null, NOW.plusSeconds(2)))

            val ratings = diary.findById(id)!!.ratings
            assertEquals(listOf(second to Mood.OKAY, parent to Mood.DISLIKED), ratings.map { it.memberId to it.mood })
            assertNull(ratings.last().comment)
            assertFalse(diary.rate(DiaryEntryId("missing"), DiaryRating(parent, Mood.LIKED, null, NOW)))
        }

    @Test
    fun `REQ-LEIS-023 the entry survives the deletion of its idea without ideaId and activityId`() =
        runTest {
            val parent = member("Mama")
            val idea = idea(parent)
            plan("a", idea, parent)
            complete("a", listOf(parent))

            ideas.delete(idea, TODAY, NOW)

            val entry = diary.findAll().single()
            assertNull(entry.ideaId)
            assertNull(entry.activityId)
            assertEquals("Zoo", entry.title)
        }

    @Test
    fun `REQ-LEIS-023 deleting a member removes their rating and participation but keeps the entry`() =
        runTest {
            val parent = member("Mama")
            val second = member("Papa")
            plan("a", idea(parent), parent)
            complete("a", listOf(second, parent))
            diary.rate(DiaryEntryId("e"), DiaryRating(second, Mood.LIKED, null, NOW))

            dbQuery(db) { MembersTable.deleteWhere { MembersTable.id eq second.value } }

            val entry = diary.findAll().single()
            assertEquals(listOf(parent), entry.participantIds)
            assertTrue(entry.ratings.isEmpty())
            assertNull(entry.completedBy)
        }
}
