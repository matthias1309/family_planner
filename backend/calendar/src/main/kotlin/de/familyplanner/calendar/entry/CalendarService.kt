package de.familyplanner.calendar.entry

import de.familyplanner.core.error.AppException
import de.familyplanner.core.member.Actor
import de.familyplanner.core.member.MemberRepository
import de.familyplanner.core.member.validatedParticipants
import de.familyplanner.core.time.parseDate
import de.familyplanner.core.time.schedule
import org.slf4j.LoggerFactory
import java.time.Clock
import java.util.UUID

/** Reading the calendar and managing free entries (REQ-CAL-001, -002). Order of checks: role, input, existence, state. */
class CalendarService(
    private val entries: CalendarEntryRepository,
    private val members: MemberRepository,
    private val clock: Clock,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val log = LoggerFactory.getLogger(CalendarService::class.java)

    suspend fun list(
        from: String,
        to: String,
    ): List<CalendarEntry> {
        val first = parseDate(from, "from")
        val last = parseDate(to, "to")
        requireRange(first, last)
        return entries.findTouching(first, last).byStart()
    }

    suspend fun get(id: CalendarEntryId): CalendarEntry = entries.findById(id) ?: throw AppException.NotFound(NOT_FOUND)

    suspend fun create(
        actor: Actor,
        input: CalendarEntryInput,
    ): CalendarEntry {
        requireParent(actor)
        val content = checked(input)
        val now = clock.instant()
        val entry =
            CalendarEntry(
                id = CalendarEntryId(newId()),
                title = content.title,
                emoji = content.emoji,
                note = content.note,
                schedule = content.schedule,
                participantIds = content.participantIds,
                origin = null,
                createdAt = now,
                updatedAt = now,
            )
        entries.create(entry, actor.id)
        log.info("Calendar entry created: {} by {}", entry.id.value, actor.id.value)
        return entry
    }

    suspend fun update(
        actor: Actor,
        id: CalendarEntryId,
        input: CalendarEntryInput,
    ): CalendarEntry {
        requireParent(actor)
        val content = checked(input)
        requireChanged(entries.updateFree(id, content, clock.instant()))
        log.info("Calendar entry updated: {} by {}", id.value, actor.id.value)
        return get(id)
    }

    suspend fun delete(
        actor: Actor,
        id: CalendarEntryId,
    ) {
        requireParent(actor)
        requireChanged(entries.deleteFree(id))
        log.info("Calendar entry deleted: {} by {}", id.value, actor.id.value)
    }

    private suspend fun checked(input: CalendarEntryInput): EntryContent =
        validated(
            input,
            schedule(input.startDate, input.startTime, input.endDate, input.endTime),
            validatedParticipants(input.participantIds, members),
        )

    private fun requireParent(actor: Actor) {
        if (!actor.isParent) throw AppException.Forbidden("Nur für Eltern")
    }

    private fun requireChanged(outcome: EntryChange) {
        when (outcome) {
            EntryChange.NOT_FOUND -> throw AppException.NotFound(NOT_FOUND)
            EntryChange.FROM_SOURCE -> throw AppException.Conflict(FROM_SOURCE)
            EntryChange.CHANGED -> Unit
        }
    }

    private companion object {
        const val NOT_FOUND = "Termin nicht gefunden"
        const val FROM_SOURCE = "Dieser Termin wird an seiner Quelle geändert"
    }
}
