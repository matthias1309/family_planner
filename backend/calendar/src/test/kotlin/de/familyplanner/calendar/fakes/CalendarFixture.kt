package de.familyplanner.calendar.fakes

import de.familyplanner.calendar.entry.Actor
import de.familyplanner.calendar.entry.CalendarEntryInput
import de.familyplanner.calendar.entry.CalendarService
import de.familyplanner.calendar.entry.ScheduleEventHandler
import de.familyplanner.core.events.DomainEvent
import de.familyplanner.core.events.ScheduledEntryPublished
import de.familyplanner.core.events.StoredEvent
import de.familyplanner.core.fakes.InMemoryMemberRepository
import de.familyplanner.core.fakes.MutableClock
import de.familyplanner.core.fakes.aMember
import de.familyplanner.core.member.Role
import java.time.Instant

/** Wires the in-memory fakes of the calendar; the clock stands on Monday 2026-12-14. */
class CalendarFixture {
    val clock = MutableClock(Instant.parse("2026-12-14T10:00:00Z"))
    val members = InMemoryMemberRepository()
    val repository = InMemoryCalendarEntryRepository()
    private var nextId = 0
    private var seq = 0L
    private var nextChild = 0
    val calendar = CalendarService(repository, members, clock) { "entry-${++nextId}" }
    val handler = ScheduleEventHandler(repository, members) { "copy-${++nextId}" }

    suspend fun parent(): Actor = Actor(members.create(aMember(role = Role.PARENT)).id, Role.PARENT)

    suspend fun child(): Actor = Actor(members.create(aMember(name = "Kind-${++nextChild}", role = Role.CHILD)).id, Role.CHILD)

    fun input(
        who: Actor,
        title: String = "Oma kommt",
        date: String = "2026-12-18",
        end: String? = null,
        time: String? = null,
    ) = CalendarEntryInput(title, null, null, date, time, end, null, listOf(who.id.value))

    fun published(
        who: List<String>,
        sourceId: String = "a1",
        title: String = "Zoo",
        date: String = "2026-12-19",
    ) = ScheduledEntryPublished(
        source = "leisure",
        sourceId = sourceId,
        targetType = "leisure.idea",
        targetId = "idea-1",
        title = title,
        emoji = "🦒",
        startDate = date,
        participantIds = who,
        publishedAt = 1_000L,
    )

    suspend fun deliver(event: DomainEvent?) = handler.handle(StoredEvent(++seq, "test", clock.instant(), event))
}
