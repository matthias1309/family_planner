package de.familyplanner.android.feature.calendar.data

import de.familyplanner.android.core.ui.schedule.formatClock
import de.familyplanner.android.core.ui.schedule.parseSchedule
import de.familyplanner.android.feature.calendar.domain.CalendarEntry
import de.familyplanner.android.feature.calendar.domain.CalendarSnapshot
import de.familyplanner.android.feature.calendar.domain.CalendarWindow
import de.familyplanner.android.feature.calendar.domain.EntryOrigin
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

internal const val CALENDAR_CACHE_VERSION = 1

/** Dateiformat des lokalen Kalenders (REQ-CAL-004), getrennt von der Domäne; Daten als ISO-Text. */
@Serializable
data class StoredCalendar(
    val version: Int = CALENDAR_CACHE_VERSION,
    val memberId: String? = null,
    val syncedAtMillis: Long = 0,
    val fromDate: String? = null,
    val toDate: String? = null,
    val entries: List<StoredEntry> = emptyList(),
    val members: List<StoredMember> = emptyList(),
)

@Serializable
data class StoredMember(
    val id: String,
    val name: String,
)

@Serializable
data class StoredEntry(
    val id: String,
    val title: String,
    val emoji: String,
    val note: String? = null,
    val startDate: String,
    val startTime: String? = null,
    val endDate: String? = null,
    val endTime: String? = null,
    val participantIds: List<String>,
    val origin: StoredOrigin? = null,
)

@Serializable
data class StoredOrigin(
    val source: String,
    val sourceId: String,
    val targetType: String,
    val targetId: String,
)

internal fun CalendarSnapshot.toStored(memberId: String) =
    StoredCalendar(
        memberId = memberId,
        syncedAtMillis = syncedAt.toEpochMilli(),
        fromDate = window.from.toString(),
        toDate = window.to.toString(),
        entries = entries.map { it.toStored() },
        members = members.map { (id, name) -> StoredMember(id, name) },
    )

private fun CalendarEntry.toStored() =
    StoredEntry(
        id = id,
        title = title,
        emoji = emoji,
        note = note,
        startDate = schedule.startDate.toString(),
        startTime = schedule.startTime?.let(::formatClock),
        endDate = schedule.endDate?.toString(),
        endTime = schedule.endTime?.let(::formatClock),
        participantIds = participantIds,
        origin = origin?.let { StoredOrigin(it.source, it.sourceId, it.targetType, it.targetId) },
    )

/** Besitzer und Stand; `null` ohne Besitzer oder mit unlesbarem Wert — der Stand zählt dann als nicht gespeichert. */
internal fun StoredCalendar.toDomain(): Pair<String, CalendarSnapshot>? {
    val owner = memberId ?: return null
    val window = storedWindow() ?: return null
    val mapped = entries.mapAllOrNull { it.toDomain() } ?: return null
    val names = members.map { it.id to it.name }
    return owner to CalendarSnapshot(window, mapped, Instant.ofEpochMilli(syncedAtMillis), names)
}

private fun StoredCalendar.storedWindow(): CalendarWindow? {
    val from = parseDate(fromDate)
    val to = parseDate(toDate)
    return if (from == null || to == null) null else CalendarWindow(from, to)
}

private fun parseDate(value: String?): LocalDate? =
    try {
        value?.let(LocalDate::parse)
    } catch (
        @Suppress("SwallowedException") e: DateTimeParseException,
    ) {
        null
    }

private fun StoredEntry.toDomain(): CalendarEntry? {
    val schedule = parseSchedule(startDate, startTime, endDate, endTime) ?: return null
    return CalendarEntry(
        id = id,
        title = title,
        emoji = emoji,
        note = note,
        schedule = schedule,
        participantIds = participantIds,
        origin = origin?.let { EntryOrigin(it.source, it.sourceId, it.targetType, it.targetId) },
    )
}
