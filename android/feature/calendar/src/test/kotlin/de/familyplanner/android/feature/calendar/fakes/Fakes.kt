package de.familyplanner.android.feature.calendar.fakes

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.Role
import de.familyplanner.android.core.data.session.Session
import de.familyplanner.android.core.ui.BerlinZone
import de.familyplanner.android.core.ui.schedule.Schedule
import de.familyplanner.android.feature.calendar.domain.CalendarCache
import de.familyplanner.android.feature.calendar.domain.CalendarEntry
import de.familyplanner.android.feature.calendar.domain.CalendarRepository
import de.familyplanner.android.feature.calendar.domain.CalendarSnapshot
import de.familyplanner.android.feature.calendar.domain.CalendarWindow
import de.familyplanner.android.feature.calendar.domain.EntryDraft
import de.familyplanner.android.feature.calendar.domain.EntryOrigin
import de.familyplanner.android.feature.calendar.domain.MemberDirectory
import de.familyplanner.android.feature.calendar.domain.Members
import kotlinx.coroutines.CompletableDeferred
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

val noon: Instant = Instant.parse("2026-12-12T12:00:00Z")
val clock: Clock = Clock.fixed(noon, BerlinZone)

/** Ein Samstag. */
val today: LocalDate = LocalDate.of(2026, 12, 12)
val parentSession = Session("tok", "p-1", "Anna", Role.PARENT, "d")
val childSession = Session("tok", "c-1", "Ben", Role.CHILD, "d")
val family: Members = listOf("p-1" to "Anna", "c-1" to "Ben")
val leisureOrigin = EntryOrigin("leisure.activity", "a-1", "leisure.idea", "i-1")
val window = CalendarWindow(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 11, 30))

// Test-Baustein: jeder Wert hat eine Vorgabe.
@Suppress("LongParameterList")
fun entry(
    id: String,
    title: String = "Oma kommt",
    day: LocalDate = today.plusDays(1),
    time: LocalTime? = null,
    endDate: LocalDate? = null,
    participantIds: List<String> = listOf("p-1", "c-1"),
    origin: EntryOrigin? = null,
    note: String? = null,
) = CalendarEntry(id, title, "👵", note, Schedule(day, time, endDate, null), participantIds, origin)

fun snapshot(vararg entries: CalendarEntry) = CalendarSnapshot(window, entries.toList(), noon, family)

/** Merkt sich Aufrufe; [failure] lässt Schreibzugriffe scheitern, [readFailure] das Lesen. */
class FakeCalendarRepository(
    var entries: List<CalendarEntry> = emptyList(),
) : CalendarRepository {
    var failure: AppError? = null
    var readFailure: AppError? = null
    val calls = mutableListOf<String>()
    var savedDraft: EntryDraft? = null

    /** Hält den nächsten Ladevorgang an, bis das Tor geöffnet wird. */
    var listGate: CompletableDeferred<Unit>? = null

    override suspend fun list(window: CalendarWindow): ApiResult<List<CalendarEntry>> {
        calls += "list ${window.from} ${window.to}"
        listGate?.also { listGate = null }?.await()
        return readFailure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(entries)
    }

    override suspend fun get(entryId: String): ApiResult<CalendarEntry> {
        calls += "get $entryId"
        return readFailure?.let { ApiResult.Failure(it) }
            ?: entries.firstOrNull { it.id == entryId }?.let { ApiResult.Success(it) }
            ?: ApiResult.Failure(AppError.NotFound)
    }

    override suspend fun create(draft: EntryDraft): ApiResult<CalendarEntry> {
        savedDraft = draft
        return write("create", entry("new"))
    }

    override suspend fun update(
        entryId: String,
        draft: EntryDraft,
    ): ApiResult<CalendarEntry> {
        savedDraft = draft
        return write("update $entryId", entry(entryId))
    }

    override suspend fun delete(entryId: String): ApiResult<Unit> {
        calls += "delete $entryId"
        return failure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(Unit)
    }

    private fun write(
        call: String,
        result: CalendarEntry,
    ): ApiResult<CalendarEntry> {
        calls += call
        return failure?.let { ApiResult.Failure(it) } ?: ApiResult.Success(result)
    }
}

class InMemoryCalendarCache(
    var stored: Pair<String, CalendarSnapshot>? = null,
) : CalendarCache {
    override suspend fun read(memberId: String) = stored?.takeIf { it.first == memberId }?.second

    override suspend fun write(
        memberId: String,
        snapshot: CalendarSnapshot,
    ) {
        stored = memberId to snapshot
    }

    override suspend fun update(
        memberId: String,
        change: (CalendarSnapshot) -> CalendarSnapshot,
    ) {
        val current = read(memberId) ?: return
        stored = memberId to change(current)
    }

    override suspend fun clear() {
        stored = null
    }
}

class FakeMemberDirectory(
    var result: ApiResult<Members> = ApiResult.Success(family),
) : MemberDirectory {
    override suspend fun members() = result
}
