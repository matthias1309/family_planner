package de.familyplanner.android.feature.calendar.domain

import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.schedule.Schedule
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import java.time.Instant
import java.time.LocalDate

/** Herkunft aus einem anderen Modul (ADR-0022); der Kalender deutet die Werte nicht. */
data class EntryOrigin(
    val source: String,
    val sourceId: String,
    val targetType: String,
    val targetId: String,
)

data class CalendarEntry(
    val id: String,
    val title: String,
    val emoji: String,
    val note: String?,
    val schedule: Schedule,
    val participantIds: List<String>,
    val origin: EntryOrigin?,
) {
    /** Freie Termine werden im Kalender gepflegt, alle anderen an ihrer Quelle (REQ-CAL-002). */
    val isFree: Boolean get() = origin == null
}

/** Abgerufener Zeitraum, beide Enden inklusive. */
data class CalendarWindow(
    val from: LocalDate,
    val to: LocalDate,
)

data class CalendarSnapshot(
    val window: CalendarWindow,
    val entries: List<CalendarEntry>,
    val syncedAt: Instant,
    /** Mit gespeichert, damit unterwegs auch die Namen stehen. */
    val members: Members = emptyList(),
)

sealed interface CalendarLoad {
    data class Fresh(
        val snapshot: CalendarSnapshot,
    ) : CalendarLoad

    /** Gespeicherter Stand, weil der Server nicht antwortet (REQ-CAL-004). */
    data class Cached(
        val snapshot: CalendarSnapshot,
        val error: AppError,
    ) : CalendarLoad

    data class Failed(
        val error: AppError,
    ) : CalendarLoad
}

/** Formularstand eines freien Termins; [entryId] `null` = neu. */
data class EntryDraft(
    val entryId: String? = null,
    val title: String = "",
    val emoji: String = "",
    val note: String = "",
    val schedule: ScheduleDraft,
) {
    companion object {
        fun of(entry: CalendarEntry) =
            EntryDraft(
                entryId = entry.id,
                title = entry.title,
                emoji = entry.emoji,
                note = entry.note.orEmpty(),
                schedule = ScheduleDraft.of(entry.schedule, entry.participantIds),
            )
    }
}

/** memberId und Name, in der Reihenfolge der Mitgliederliste. */
typealias Members = List<Pair<String, String>>

data class EntryDetail(
    val entry: CalendarEntry,
    val members: Members,
    val isOffline: Boolean = false,
)
