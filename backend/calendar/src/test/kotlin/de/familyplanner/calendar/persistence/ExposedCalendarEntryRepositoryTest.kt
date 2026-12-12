package de.familyplanner.calendar.persistence

import de.familyplanner.calendar.entry.CalendarEntry
import de.familyplanner.calendar.entry.CalendarEntryId
import de.familyplanner.calendar.entry.EntryChange
import de.familyplanner.calendar.entry.EntryContent
import de.familyplanner.calendar.entry.EntryOrigin
import de.familyplanner.core.fakes.MutableClock
import de.familyplanner.core.fakes.aMember
import de.familyplanner.core.member.ExposedMemberRepository
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.Role
import de.familyplanner.core.persistence.DatabaseFactory
import de.familyplanner.core.persistence.MembersTable
import de.familyplanner.core.persistence.dbQuery
import de.familyplanner.core.time.schedule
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private val NOW: Instant = Instant.parse("2026-12-14T10:00:00Z")

class ExposedCalendarEntryRepositoryTest {
    @TempDir
    lateinit var dir: Path

    private lateinit var db: Database
    private lateinit var repository: ExposedCalendarEntryRepository

    @BeforeTest
    fun setUp() {
        db = DatabaseFactory.create(dir.resolve("t.db"), MutableClock(NOW))
        repository = ExposedCalendarEntryRepository(db)
    }

    private suspend fun member(name: String): MemberId = ExposedMemberRepository(db).create(aMember(name = name, role = Role.PARENT)).id

    private fun content(
        who: List<MemberId>,
        date: String,
        end: String? = null,
        title: String = "Oma kommt",
    ) = EntryContent(title, "📅", "Kuchen", schedule(date, "15:00", end, "18:00"), who)

    private suspend fun create(
        id: String,
        content: EntryContent,
    ): CalendarEntry {
        val entry =
            CalendarEntry(
                CalendarEntryId(id),
                content.title,
                content.emoji,
                content.note,
                content.schedule,
                content.participantIds,
                null,
                NOW,
                NOW,
            )
        repository.create(entry, content.participantIds.first())
        return entry
    }

    @Test
    fun `REQ-CAL-002 a free entry is stored with participants in order`() =
        runTest {
            val first = member("Mama")
            val second = member("Papa")

            val entry = create("e", content(listOf(second, first), "2026-12-18", "2026-12-19"))

            assertEquals(entry, repository.findById(entry.id))
            assertNull(repository.findById(CalendarEntryId("missing")))
        }

    @Test
    fun `REQ-CAL-001 the range query includes entries overlapping its edges`() =
        runTest {
            val who = listOf(member("Mama"))
            create("before", content(who, "2026-12-12", "2026-12-13"))
            create("overlapsStart", content(who, "2026-12-12", "2026-12-14"))
            create("lastDay", content(who, "2026-12-20", "2026-12-22"))
            create("after", content(who, "2026-12-21"))

            val found = repository.findTouching(LocalDate.parse("2026-12-14"), LocalDate.parse("2026-12-20"))

            assertEquals(setOf("overlapsStart", "lastDay"), found.map { it.id.value }.toSet())
        }

    @Test
    fun `REQ-CAL-002 only free entries are changed or deleted`() =
        runTest {
            val who = listOf(member("Mama"))
            create("free", content(who, "2026-12-18"))
            repository.upsertFromSource(
                CalendarEntryId("copy"),
                EntryOrigin("leisure", "a1", "leisure.idea", "i1"),
                content(who, "2026-12-19"),
                NOW,
            )

            assertEquals(EntryChange.CHANGED, repository.updateFree(CalendarEntryId("free"), content(who, "2026-12-20"), NOW))
            assertEquals(EntryChange.FROM_SOURCE, repository.updateFree(CalendarEntryId("copy"), content(who, "2026-12-20"), NOW))
            assertEquals(EntryChange.NOT_FOUND, repository.updateFree(CalendarEntryId("x"), content(who, "2026-12-20"), NOW))
            assertEquals(EntryChange.FROM_SOURCE, repository.deleteFree(CalendarEntryId("copy")))
            assertEquals(EntryChange.CHANGED, repository.deleteFree(CalendarEntryId("free")))
            assertEquals(EntryChange.NOT_FOUND, repository.deleteFree(CalendarEntryId("free")))
        }

    @Test
    fun `REQ-CAL-003 entries of a source are upserted by source and source id`() =
        runTest {
            val who = listOf(member("Mama"))
            val origin = EntryOrigin("leisure", "a1", "leisure.idea", "i1")
            val later = NOW.plusSeconds(60)

            repository.upsertFromSource(CalendarEntryId("first"), origin, content(who, "2026-12-19"), NOW)
            repository.upsertFromSource(CalendarEntryId("second"), origin, content(who, "2026-12-20", title = "Zoo"), later)

            val stored = assertNotNull(repository.findById(CalendarEntryId("first")))
            assertEquals(origin, stored.origin)
            assertEquals("Zoo" to "2026-12-20", stored.title to stored.schedule.startDate.toString())
            assertEquals(NOW to later, stored.createdAt to stored.updatedAt)
            assertNull(repository.findById(CalendarEntryId("second")))

            repository.deleteFromSource("leisure", "a1")
            repository.deleteFromSource("leisure", "a1")
            assertNull(repository.findById(CalendarEntryId("first")))
        }

    @Test
    fun `REQ-CAL-002 removing a member removes the participation but keeps the entry`() =
        runTest {
            val staying = member("Mama")
            val leaving = member("Papa")
            create("e", content(listOf(leaving, staying), "2026-12-18"))

            dbQuery(db) { MembersTable.deleteWhere { MembersTable.id eq leaving.value } }

            assertEquals(listOf(staying), repository.findById(CalendarEntryId("e"))?.participantIds)
        }
}
