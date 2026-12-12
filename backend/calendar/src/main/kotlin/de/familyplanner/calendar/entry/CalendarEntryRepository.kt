package de.familyplanner.calendar.entry

import de.familyplanner.core.member.MemberId
import java.time.Instant
import java.time.LocalDate

/** Result of a conditional write on a free entry. */
enum class EntryChange { CHANGED, NOT_FOUND, FROM_SOURCE }

interface CalendarEntryRepository {
    /** Entries with at least one day in [from]..[to], unsorted. */
    suspend fun findTouching(
        from: LocalDate,
        to: LocalDate,
    ): List<CalendarEntry>

    suspend fun findById(id: CalendarEntryId): CalendarEntry?

    /** Stores a free entry. */
    suspend fun create(
        entry: CalendarEntry,
        by: MemberId,
    )

    /** Replaces the content, atomic: only of a free entry. */
    suspend fun updateFree(
        id: CalendarEntryId,
        content: EntryContent,
        at: Instant,
    ): EntryChange

    /** Deletes, atomic: only a free entry. */
    suspend fun deleteFree(id: CalendarEntryId): EntryChange

    /** Creates (with [newId]) or replaces the copy identified by the source and source id of [origin]. */
    suspend fun upsertFromSource(
        newId: CalendarEntryId,
        origin: EntryOrigin,
        content: EntryContent,
        at: Instant,
    )

    /** Removes the copy if there is one. */
    suspend fun deleteFromSource(
        source: String,
        sourceId: String,
    )
}
