package de.familyplanner.android.feature.calendar.domain

import de.familyplanner.android.core.data.ApiResult

interface CalendarRepository {
    suspend fun list(window: CalendarWindow): ApiResult<List<CalendarEntry>>

    suspend fun get(entryId: String): ApiResult<CalendarEntry>

    suspend fun create(draft: EntryDraft): ApiResult<CalendarEntry>

    suspend fun update(
        entryId: String,
        draft: EntryDraft,
    ): ApiResult<CalendarEntry>

    suspend fun delete(entryId: String): ApiResult<Unit>
}

/** Lokaler Stand für unterwegs (REQ-CAL-004, ADR-0018). */
interface CalendarCache {
    /** Gespeicherter Stand für dieses Mitglied, sonst `null`. */
    suspend fun read(memberId: String): CalendarSnapshot?

    suspend fun write(
        memberId: String,
        snapshot: CalendarSnapshot,
    )

    /** Ändert den Stand dieses Mitglieds atomar; ohne passenden Stand geschieht nichts. */
    suspend fun update(
        memberId: String,
        change: (CalendarSnapshot) -> CalendarSnapshot,
    )

    suspend fun clear()
}

interface MemberDirectory {
    suspend fun members(): ApiResult<Members>
}
