package de.familyplanner.calendar.persistence

import de.familyplanner.calendar.CALENDAR_SUBSCRIBER
import de.familyplanner.calendar.entry.ScheduleEventHandler
import de.familyplanner.core.events.DomainEvent
import de.familyplanner.core.events.DomainEventDispatcher
import de.familyplanner.core.events.ScheduledEntryPublished
import de.familyplanner.core.events.ScheduledEntryWithdrawn
import de.familyplanner.core.events.recordEvent
import de.familyplanner.core.fakes.MutableClock
import de.familyplanner.core.fakes.aMember
import de.familyplanner.core.member.ExposedMemberRepository
import de.familyplanner.core.member.Role
import de.familyplanner.core.persistence.DatabaseFactory
import de.familyplanner.core.persistence.EventCursorsTable
import de.familyplanner.core.persistence.dbQuery
import kotlinx.coroutines.test.runTest
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

private val NOW: Instant = Instant.parse("2026-12-14T10:00:00Z")

class CalendarSubscriptionTest {
    @TempDir
    lateinit var dir: Path

    @Test
    fun `REQ-CAL-003 delivery and redelivery give the same calendar`() =
        runTest {
            val db = DatabaseFactory.create(dir.resolve("t.db"), MutableClock(NOW))
            val members = ExposedMemberRepository(db)
            val repository = ExposedCalendarEntryRepository(db)
            val handler = ScheduleEventHandler(repository, members)
            val dispatcher = DomainEventDispatcher(db)
            dispatcher.subscribe(CALENDAR_SUBSCRIBER, handler::handle)
            val parent = members.create(aMember(name = "Mama", role = Role.PARENT)).id

            fun published(sourceId: String) =
                ScheduledEntryPublished(
                    source = "leisure",
                    sourceId = sourceId,
                    targetType = "leisure.idea",
                    targetId = "i1",
                    title = "Zoo",
                    emoji = "🦒",
                    startDate = "2026-12-19",
                    participantIds = listOf(parent.value),
                    publishedAt = NOW.toEpochMilli(),
                )

            suspend fun record(event: DomainEvent) = dbQuery(db) { recordEvent(event, NOW) }

            suspend fun stored() =
                repository
                    .findTouching(LocalDate.parse("2026-12-19"), LocalDate.parse("2026-12-19"))
                    .map { it.origin?.sourceId }

            record(published("kept"))
            record(published("cancelled"))
            record(ScheduledEntryWithdrawn("leisure", "cancelled", NOW.toEpochMilli()))

            dispatcher.dispatchPending()
            dispatcher.dispatchPending()
            assertEquals(listOf("kept"), stored())

            dbQuery(db) { EventCursorsTable.deleteAll() }
            dispatcher.dispatchPending()
            assertEquals(listOf("kept"), stored())
        }
}
