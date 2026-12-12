package de.familyplanner.calendar.fakes

import de.familyplanner.calendar.entry.CalendarEntry
import de.familyplanner.calendar.entry.CalendarEntryId
import de.familyplanner.calendar.entry.CalendarEntryRepository
import de.familyplanner.calendar.entry.EntryChange
import de.familyplanner.calendar.entry.EntryContent
import de.familyplanner.calendar.entry.EntryOrigin
import de.familyplanner.core.member.MemberId
import java.time.Instant
import java.time.LocalDate

/** Same rules as the KDoc of [CalendarEntryRepository]. */
class InMemoryCalendarEntryRepository : CalendarEntryRepository {
    val entries = mutableMapOf<CalendarEntryId, CalendarEntry>()

    override suspend fun findTouching(
        from: LocalDate,
        to: LocalDate,
    ): List<CalendarEntry> = entries.values.filter { it.schedule.touches(from, to) }

    override suspend fun findById(id: CalendarEntryId): CalendarEntry? = entries[id]

    override suspend fun create(
        entry: CalendarEntry,
        by: MemberId,
    ) {
        entries[entry.id] = entry
    }

    override suspend fun updateFree(
        id: CalendarEntryId,
        content: EntryContent,
        at: Instant,
    ): EntryChange = changeFree(id) { entries[id] = it.withContent(content, at) }

    override suspend fun deleteFree(id: CalendarEntryId): EntryChange = changeFree(id) { entries.remove(id) }

    override suspend fun upsertFromSource(
        newId: CalendarEntryId,
        origin: EntryOrigin,
        content: EntryContent,
        at: Instant,
    ) {
        val existing = bySource(origin.source, origin.sourceId)
        entries[existing?.id ?: newId] =
            existing?.withContent(content, at)?.copy(origin = origin)
                ?: CalendarEntry(
                    newId,
                    content.title,
                    content.emoji,
                    content.note,
                    content.schedule,
                    content.participantIds,
                    origin,
                    at,
                    at,
                )
    }

    override suspend fun deleteFromSource(
        source: String,
        sourceId: String,
    ) {
        bySource(source, sourceId)?.let { entries.remove(it.id) }
    }

    private fun bySource(
        source: String,
        sourceId: String,
    ) = entries.values.firstOrNull { it.origin?.source == source && it.origin?.sourceId == sourceId }

    private fun changeFree(
        id: CalendarEntryId,
        change: (CalendarEntry) -> Unit,
    ): EntryChange {
        val entry = entries[id] ?: return EntryChange.NOT_FOUND
        if (!entry.isFree) return EntryChange.FROM_SOURCE
        change(entry)
        return EntryChange.CHANGED
    }

    private fun CalendarEntry.withContent(
        content: EntryContent,
        at: Instant,
    ) = copy(
        title = content.title,
        emoji = content.emoji,
        note = content.note,
        schedule = content.schedule,
        participantIds = content.participantIds,
        updatedAt = at,
    )
}
