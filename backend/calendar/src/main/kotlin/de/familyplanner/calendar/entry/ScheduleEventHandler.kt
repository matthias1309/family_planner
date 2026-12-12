package de.familyplanner.calendar.entry

import de.familyplanner.core.events.ScheduledEntryPublished
import de.familyplanner.core.events.ScheduledEntryWithdrawn
import de.familyplanner.core.events.StoredEvent
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.member.MemberRepository
import org.slf4j.LoggerFactory
import java.time.Instant
import java.util.UUID

/**
 * Keeps the copies of other modules' entries (ADR-0022); safe to call twice for the same event (ADR-0016). It must not
 * reject a payload: a failing subscriber stops at that event for good.
 */
class ScheduleEventHandler(
    private val entries: CalendarEntryRepository,
    private val members: MemberRepository,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val log = LoggerFactory.getLogger(ScheduleEventHandler::class.java)

    suspend fun handle(stored: StoredEvent) {
        when (val event = stored.event) {
            is ScheduledEntryPublished -> upsert(stored.seq, event)
            is ScheduledEntryWithdrawn -> entries.deleteFromSource(event.source, event.sourceId)
            else -> return
        }
    }

    private suspend fun upsert(
        seq: Long,
        event: ScheduledEntryPublished,
    ) {
        val known = members.findAll().map { it.id }.toSet()
        val (participants, removed) =
            event.participantIds
                .map(::MemberId)
                .distinct()
                .partition { it in known }
        if (removed.isNotEmpty()) log.warn("Skipping {} unknown participants of seq {}", removed.size, seq)
        entries.upsertFromSource(
            newId = CalendarEntryId(newId()),
            origin = EntryOrigin(event.source, event.sourceId, event.targetType, event.targetId),
            content =
                EntryContent(
                    title = event.title.take(ENTRY_TITLE_MAX),
                    emoji = event.emoji.take(ENTRY_EMOJI_MAX),
                    note = event.note?.take(ENTRY_NOTE_MAX),
                    schedule = event.schedule(),
                    participantIds = participants,
                ),
            at = Instant.ofEpochMilli(event.publishedAt),
        )
    }
}
