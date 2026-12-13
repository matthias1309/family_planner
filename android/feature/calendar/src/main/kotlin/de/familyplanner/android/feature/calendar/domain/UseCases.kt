package de.familyplanner.android.feature.calendar.domain

import de.familyplanner.android.core.data.ApiResult
import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.data.session.SessionStore
import de.familyplanner.android.core.ui.BerlinZone
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Clock
import java.time.LocalDate

/** Verbindungsprobleme, bei denen der gespeicherte Stand gezeigt wird (ADR-0018). */
private fun AppError.allowsCache() = this == AppError.Network || this == AppError.Certificate || this == AppError.Server

class LoadCalendarUseCase(
    private val repository: CalendarRepository,
    private val members: MemberDirectory,
    private val cache: CalendarCache,
    private val sessions: SessionStore,
    private val clock: Clock = Clock.system(BerlinZone),
) {
    /** Gespeicherter Stand, um ihn vor der Server-Antwort zu zeigen; ohne Session `null`. */
    suspend fun stored(): CalendarSnapshot? {
        val memberId = sessions.current?.memberId ?: return null
        return cache.read(memberId)
    }

    suspend operator fun invoke(): CalendarLoad {
        val memberId = sessions.current?.memberId ?: return CalendarLoad.Failed(AppError.Unauthorized)
        val window = calendarWindow(LocalDate.now(clock))
        return coroutineScope {
            val entries = async { repository.list(window) }
            val names = async { (members.members() as? ApiResult.Success)?.data }
            val loadedNames = names.await()
            when (val result = entries.await()) {
                is ApiResult.Success -> fresh(memberId, window, result.data, loadedNames)
                is ApiResult.Failure -> fallback(memberId, result.error)
            }
        }
    }

    private suspend fun fresh(
        memberId: String,
        window: CalendarWindow,
        entries: List<CalendarEntry>,
        names: Members?,
    ): CalendarLoad {
        // Ohne neue Mitgliederliste bleiben die gespeicherten Namen.
        val known = names ?: cache.read(memberId)?.members.orEmpty()
        val snapshot = CalendarSnapshot(window, entries, clock.instant(), known)
        cache.write(memberId, snapshot)
        return CalendarLoad.Fresh(snapshot)
    }

    private suspend fun fallback(
        memberId: String,
        error: AppError,
    ): CalendarLoad {
        // Abgelehnte Anmeldung: nichts vom bisherigen Mitglied aufheben.
        if (error == AppError.Unauthorized) cache.clear()
        val cached = if (error.allowsCache()) cache.read(memberId) else null
        return if (cached != null) CalendarLoad.Cached(cached, error) else CalendarLoad.Failed(error)
    }
}

/** Ein Eintrag mit Mitgliederliste; ohne Verbindung der gespeicherte, dann nur zum Lesen. */
class LoadEntryUseCase(
    private val repository: CalendarRepository,
    private val members: MemberDirectory,
    private val cache: CalendarCache,
    private val sessions: SessionStore,
) {
    suspend operator fun invoke(entryId: String): ApiResult<EntryDetail> =
        coroutineScope {
            val entry = async { repository.get(entryId) }
            // Ohne Mitgliederliste fehlen nur die Namen (Fallback im UI).
            val loaded = async { (members.members() as? ApiResult.Success)?.data.orEmpty() }
            val names = loaded.await()
            when (val result = entry.await()) {
                is ApiResult.Success -> ApiResult.Success(EntryDetail(result.data, names))
                is ApiResult.Failure -> stored(entryId, result.error)?.let { ApiResult.Success(it) } ?: result
            }
        }

    private suspend fun stored(
        entryId: String,
        error: AppError,
    ): EntryDetail? {
        val memberId = sessions.current?.memberId?.takeIf { error.allowsCache() } ?: return null
        val snapshot = cache.read(memberId) ?: return null
        val entry = snapshot.entries.firstOrNull { it.id == entryId } ?: return null
        return EntryDetail(entry, snapshot.members, isOffline = true)
    }
}

class SaveEntryUseCase(
    private val repository: CalendarRepository,
) {
    suspend operator fun invoke(draft: EntryDraft): ApiResult<CalendarEntry> {
        validateEntry(draft)?.let { return ApiResult.Failure(it) }
        val trimmed = draft.copy(title = draft.title.trim(), emoji = draft.emoji.trim(), note = draft.note.trim())
        return draft.entryId?.let { repository.update(it, trimmed) } ?: repository.create(trimmed)
    }
}

class DeleteEntryUseCase(
    private val repository: CalendarRepository,
    private val cache: CalendarCache,
    private val sessions: SessionStore,
) {
    /** Der gelöschte Eintrag verschwindet auch aus dem lokalen Stand, damit er nicht kurz wieder auftaucht. */
    suspend operator fun invoke(entryId: String): ApiResult<Unit> {
        val result = repository.delete(entryId)
        val memberId = sessions.current?.memberId
        val isGone = result is ApiResult.Success || result == ApiResult.Failure(AppError.NotFound)
        if (isGone && memberId != null) {
            cache.update(memberId) { snapshot -> snapshot.copy(entries = snapshot.entries.filterNot { it.id == entryId }) }
        }
        return result
    }
}
