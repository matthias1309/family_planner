package de.familyplanner.calendar.entry

import de.familyplanner.core.error.AppException
import de.familyplanner.core.error.validatedName
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.time.SCHEDULE_ORDER
import de.familyplanner.core.time.Schedule
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

const val ENTRY_TITLE_MAX = 40
const val ENTRY_EMOJI_MAX = 16
const val ENTRY_NOTE_MAX = 500
const val DEFAULT_ENTRY_EMOJI = "📅"
const val RANGE_DAYS_MAX = 366L

@JvmInline
value class CalendarEntryId(
    val value: String,
)

/** Where an entry of another module comes from and where it leads back to (ADR-0022); opaque to the calendar. */
data class EntryOrigin(
    val source: String,
    val sourceId: String,
    val targetType: String,
    val targetId: String,
)

data class CalendarEntry(
    val id: CalendarEntryId,
    val title: String,
    val emoji: String,
    val note: String?,
    val schedule: Schedule,
    val participantIds: List<MemberId>,
    val origin: EntryOrigin?,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    /** A free entry belongs to the calendar itself; all others are read-only copies. */
    val isFree: Boolean get() = origin == null
}

/** Raw API values of a free entry. */
data class CalendarEntryInput(
    val title: String,
    val emoji: String?,
    val note: String?,
    val startDate: String,
    val startTime: String?,
    val endDate: String?,
    val endTime: String?,
    val participantIds: List<String>,
)

/** The checked content of an entry. */
data class EntryContent(
    val title: String,
    val emoji: String,
    val note: String?,
    val schedule: Schedule,
    val participantIds: List<MemberId>,
)

/** Trims and checks the texts of [input]; schedule and participants have been checked by the caller. */
fun validated(
    input: CalendarEntryInput,
    schedule: Schedule,
    participantIds: List<MemberId>,
): EntryContent {
    val title = validatedName(input.title, "Titel", ENTRY_TITLE_MAX)
    val emoji = input.emoji?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_ENTRY_EMOJI
    if (emoji.length > ENTRY_EMOJI_MAX) throw AppException.Validation("Symbol ist zu lang")
    val note = input.note?.trim()?.takeIf { it.isNotEmpty() }
    if (note != null && note.length > ENTRY_NOTE_MAX) {
        throw AppException.Validation("Notiz darf höchstens $ENTRY_NOTE_MAX Zeichen lang sein")
    }
    return EntryContent(title, emoji, note, schedule, participantIds)
}

/** Both ends count; a range covers at most [RANGE_DAYS_MAX] days. */
fun requireRange(
    from: LocalDate,
    to: LocalDate,
) {
    if (to < from) throw AppException.Validation("Ungültiger Zeitraum")
    if (ChronoUnit.DAYS.between(from, to) >= RANGE_DAYS_MAX) throw AppException.Validation("Zeitraum zu lang")
}

fun List<CalendarEntry>.byStart(): List<CalendarEntry> =
    sortedWith(
        compareBy<CalendarEntry, Schedule>(SCHEDULE_ORDER) { it.schedule }.thenBy { it.title }.thenBy { it.id.value },
    )
