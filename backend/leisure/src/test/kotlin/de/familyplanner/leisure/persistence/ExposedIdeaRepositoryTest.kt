package de.familyplanner.leisure.persistence

import de.familyplanner.core.fakes.MutableClock
import de.familyplanner.core.fakes.aMember
import de.familyplanner.core.member.ExposedMemberRepository
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.Role
import de.familyplanner.core.persistence.DatabaseFactory
import de.familyplanner.core.persistence.MembersTable
import de.familyplanner.core.persistence.dbQuery
import de.familyplanner.leisure.idea.Idea
import de.familyplanner.leisure.idea.IdeaChange
import de.familyplanner.leisure.idea.IdeaCost
import de.familyplanner.leisure.idea.IdeaDeletion
import de.familyplanner.leisure.idea.IdeaDuration
import de.familyplanner.leisure.idea.IdeaId
import de.familyplanner.leisure.idea.IdeaInput
import de.familyplanner.leisure.idea.IdeaSetting
import de.familyplanner.leisure.idea.IdeaStatus
import kotlinx.coroutines.test.runTest
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDate
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val NOW: Instant = Instant.parse("2026-12-14T10:00:00Z")
private val TODAY: LocalDate = LocalDate.parse("2026-12-14")

class ExposedIdeaRepositoryTest {
    @TempDir
    lateinit var dir: Path

    private lateinit var db: Database
    private lateinit var repository: ExposedIdeaRepository

    @BeforeTest
    fun setUp() {
        db = DatabaseFactory.create(dir.resolve("t.db"), MutableClock(NOW))
        repository = ExposedIdeaRepository(db)
    }

    private suspend fun member(name: String): MemberId = ExposedMemberRepository(db).create(aMember(name = name, role = Role.CHILD)).id

    private fun idea(
        id: String,
        author: MemberId,
        status: IdeaStatus = IdeaStatus.PENDING,
    ) = Idea(
        id = IdeaId(id),
        title = "Zoo",
        emoji = "🦒",
        note = null,
        link = null,
        setting = null,
        cost = null,
        duration = null,
        status = status,
        rejectionReason = null,
        authorId = author,
        voterIds = emptyList(),
        createdAt = NOW,
        updatedAt = NOW,
        decidedAt = null,
    )

    @Test
    fun `REQ-LEIS-001 idea with all fields can be read back`() =
        runTest {
            val created =
                idea("a", member("Lea")).copy(
                    note = "Mit Oma",
                    link = "https://zoo.example",
                    setting = IdeaSetting.OUTDOOR,
                    cost = IdeaCost.HIGH,
                    duration = IdeaDuration.FULL_DAY,
                )

            repository.create(created)

            assertEquals(created, repository.findById(created.id))
            assertEquals(listOf(created), repository.findAll())
            assertNull(repository.findById(IdeaId("missing")))
        }

    @Test
    fun `REQ-LEIS-003 parent edit replaces content and keeps status`() =
        runTest {
            val original = idea("a", member("Lea"), IdeaStatus.APPROVED).copy(note = "alt")
            repository.create(original)
            val later = NOW.plusSeconds(60)

            val outcome = repository.updateContent(original.id, IdeaInput("Kino", "🎬"), later)

            assertEquals(IdeaChange.CHANGED, outcome)
            assertEquals(original.copy(title = "Kino", emoji = "🎬", note = null, updatedAt = later), repository.findById(original.id))
            assertEquals(IdeaChange.NOT_FOUND, repository.updateContent(IdeaId("missing"), IdeaInput("x", "y"), later))
        }

    @Test
    fun `REQ-LEIS-003 resubmit returns a rejected idea to pending`() =
        runTest {
            val author = member("Lea")
            val parent = member("Mama")
            repository.create(idea("a", author))
            repository.decide(IdeaId("a"), approve = false, reason = "Nein", by = parent, at = NOW, seen = NOW)

            val outcome = repository.resubmit(IdeaId("a"), author, IdeaInput("Kino", "🎬"), NOW)

            val stored = checkNotNull(repository.findById(IdeaId("a")))
            assertEquals(IdeaChange.CHANGED, outcome)
            assertEquals(IdeaStatus.PENDING, stored.status)
            assertNull(stored.rejectionReason)
            assertNull(stored.decidedAt)
            assertEquals("Kino", stored.title)
        }

    @Test
    fun `REQ-LEIS-003 resubmit never touches approved or foreign ideas`() =
        runTest {
            val author = member("Lea")
            val sibling = member("Ben")
            repository.create(idea("approved", author, IdeaStatus.APPROVED))
            repository.create(idea("pending", author))
            val input = IdeaInput("Kino", "🎬")

            assertEquals(IdeaChange.WRONG_STATE, repository.resubmit(IdeaId("approved"), author, input, NOW))
            assertEquals(IdeaChange.WRONG_STATE, repository.resubmit(IdeaId("pending"), sibling, input, NOW))
            assertEquals(IdeaChange.NOT_FOUND, repository.resubmit(IdeaId("missing"), author, input, NOW))
            assertEquals(listOf("Zoo", "Zoo"), repository.findAll().map { it.title })
        }

    @Test
    fun `REQ-LEIS-002 an idea is decided only once`() =
        runTest {
            val parent = member("Mama")
            repository.create(idea("a", member("Lea")))

            assertEquals(
                IdeaChange.CHANGED,
                repository.decide(IdeaId("a"), approve = true, reason = null, by = parent, at = NOW, seen = NOW),
            )
            assertEquals(
                IdeaChange.WRONG_STATE,
                repository.decide(IdeaId("a"), approve = false, reason = "x", by = parent, at = NOW, seen = NOW),
            )
            assertEquals(
                IdeaChange.NOT_FOUND,
                repository.decide(IdeaId("b"), approve = true, reason = null, by = parent, at = NOW, seen = NOW),
            )
            assertEquals(IdeaStatus.APPROVED, repository.findById(IdeaId("a"))?.status)
            assertEquals(NOW, repository.findById(IdeaId("a"))?.decidedAt)
        }

    @Test
    fun `REQ-LEIS-002 a decision on an outdated version changes nothing`() =
        runTest {
            val author = member("Lea")
            val parent = member("Mama")
            repository.create(idea("a", author))
            repository.resubmit(IdeaId("a"), author, IdeaInput("Kino", "🎬"), NOW.plusSeconds(60))

            val outcome = repository.decide(IdeaId("a"), approve = true, reason = null, by = parent, at = NOW, seen = NOW)

            assertEquals(IdeaChange.STALE, outcome)
            assertEquals(IdeaStatus.PENDING, repository.findById(IdeaId("a"))?.status)
        }

    @Test
    fun `REQ-LEIS-005 votes are unique, ordered by time and removable`() =
        runTest {
            val first = member("Lea")
            val second = member("Ben")
            repository.create(idea("a", first, IdeaStatus.APPROVED))

            repository.addVote(IdeaId("a"), second, NOW)
            repository.addVote(IdeaId("a"), first, NOW.plusSeconds(1))
            assertEquals(IdeaChange.CHANGED, repository.addVote(IdeaId("a"), second, NOW.plusSeconds(2)))

            assertEquals(listOf(second, first), repository.findById(IdeaId("a"))?.voterIds)
            assertEquals(listOf(second, first), repository.findAll().single().voterIds)
            assertEquals(IdeaChange.CHANGED, repository.removeVote(IdeaId("a"), second))
            assertEquals(IdeaChange.CHANGED, repository.removeVote(IdeaId("a"), second))
            assertEquals(listOf(first), repository.findById(IdeaId("a"))?.voterIds)
        }

    @Test
    fun `REQ-LEIS-005 only approved ideas can be voted`() =
        runTest {
            val author = member("Lea")
            repository.create(idea("a", author))

            assertEquals(IdeaChange.WRONG_STATE, repository.addVote(IdeaId("a"), author, NOW))
            assertEquals(IdeaChange.NOT_FOUND, repository.addVote(IdeaId("missing"), author, NOW))
            assertEquals(IdeaChange.NOT_FOUND, repository.removeVote(IdeaId("missing"), author))
        }

    @Test
    fun `REQ-LEIS-003 deleting an idea removes its votes`() =
        runTest {
            val author = member("Lea")
            repository.create(idea("a", author, IdeaStatus.APPROVED))
            repository.addVote(IdeaId("a"), author, NOW)

            assertEquals(IdeaDeletion.DELETED, repository.delete(IdeaId("a"), TODAY, NOW))
            assertEquals(IdeaDeletion.NOT_FOUND, repository.delete(IdeaId("a"), TODAY, NOW))
            assertEquals(0L, dbQuery(db) { LeisureIdeaVotesTable.selectAll().count() })
        }

    @Test
    fun `REQ-LEIS-003 removing a member removes its ideas and votes`() =
        runTest {
            val leaving = member("Lea")
            val staying = member("Ben")
            repository.create(idea("gone", leaving, IdeaStatus.APPROVED))
            repository.create(idea("kept", staying, IdeaStatus.APPROVED))
            repository.addVote(IdeaId("kept"), leaving, NOW)

            dbQuery(db) { MembersTable.deleteWhere { MembersTable.id eq leaving.value } }

            assertEquals(listOf("kept"), repository.findAll().map { it.id.value })
            assertTrue(
                repository
                    .findAll()
                    .single()
                    .voterIds
                    .isEmpty(),
            )
        }

    @Test
    fun `REQ-LEIS-001 database rejects unknown status values`() =
        runTest {
            val author = member("Lea")

            assertFailsWith<Exception> {
                dbQuery(db) {
                    LeisureIdeasTable.insert {
                        it[id] = "a"
                        it[title] = "Zoo"
                        it[emoji] = "🦒"
                        it[status] = "DONE"
                        it[authorId] = author.value
                        it[createdAt] = 0
                        it[updatedAt] = 0
                    }
                }
            }
        }
}
