package de.familyplanner.android.app

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.feature.calendar.domain.CalendarCache
import de.familyplanner.android.feature.calendar.domain.CalendarEntry
import de.familyplanner.android.feature.calendar.domain.CalendarRepository
import de.familyplanner.android.feature.calendar.domain.CalendarSnapshot
import de.familyplanner.android.feature.calendar.domain.CalendarWindow
import de.familyplanner.android.feature.calendar.domain.EntryDraft
import de.familyplanner.android.feature.calendar.domain.LoadCalendarUseCase
import de.familyplanner.android.feature.calendar.domain.MemberDirectory
import de.familyplanner.android.feature.calendar.domain.Members
import de.familyplanner.android.feature.calendar.ui.list.CalendarViewModel
import de.familyplanner.android.feature.calendar.ui.today.TodayNextViewModel

/** Liefert [entries] für jedes Fenster; Schreiben gibt es in den Navigationstests nicht. */
class StaticCalendarRepository(
    var entries: List<CalendarEntry> = emptyList(),
) : CalendarRepository {
    private val missing = ApiResult.Failure(AppError.NotFound)

    override suspend fun list(window: CalendarWindow) = ApiResult.Success(entries)

    override suspend fun get(entryId: String) = missing

    override suspend fun create(draft: EntryDraft) = missing

    override suspend fun update(
        entryId: String,
        draft: EntryDraft,
    ) = missing

    override suspend fun delete(entryId: String) = missing
}

class MemoryCalendarCache : CalendarCache {
    var cleared = false

    override suspend fun read(memberId: String): CalendarSnapshot? = null

    override suspend fun write(
        memberId: String,
        snapshot: CalendarSnapshot,
    ) = Unit

    override suspend fun update(
        memberId: String,
        change: (CalendarSnapshot) -> CalendarSnapshot,
    ) = Unit

    override suspend fun clear() {
        cleared = true
    }
}

private object NoMembers : MemberDirectory {
    override suspend fun members(): ApiResult<Members> = ApiResult.Success(emptyList())
}

fun calendarViewModel(
    sessions: SessionStore,
    repository: CalendarRepository,
    cache: CalendarCache,
) = CalendarViewModel(sessions, LoadCalendarUseCase(repository, NoMembers, cache, sessions))

fun todayNextViewModel(
    sessions: SessionStore,
    repository: CalendarRepository,
    cache: CalendarCache,
) = TodayNextViewModel(sessions, LoadCalendarUseCase(repository, NoMembers, cache, sessions))
