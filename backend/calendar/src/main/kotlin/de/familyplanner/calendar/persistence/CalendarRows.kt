package de.familyplanner.calendar.persistence

import de.familyplanner.calendar.entry.CalendarEntry
import de.familyplanner.calendar.entry.CalendarEntryId
import de.familyplanner.calendar.entry.EntryContent
import de.familyplanner.calendar.entry.EntryOrigin
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.time.Schedule
import de.familyplanner.core.time.formatTime
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Everything but the participants, which live in their own table. */
internal fun UpdateBuilder<*>.setContent(content: EntryContent) {
    this[CalendarEntriesTable.title] = content.title
    this[CalendarEntriesTable.emoji] = content.emoji
    this[CalendarEntriesTable.note] = content.note
    this[CalendarEntriesTable.startDate] = content.schedule.startDate.toString()
    this[CalendarEntriesTable.startTime] = content.schedule.startTime?.let(::formatTime)
    this[CalendarEntriesTable.endDate] = content.schedule.endDate?.toString()
    this[CalendarEntriesTable.endTime] = content.schedule.endTime?.let(::formatTime)
    this[CalendarEntriesTable.lastDate] = content.schedule.lastDate.toString()
}

internal fun UpdateBuilder<*>.setOrigin(origin: EntryOrigin?) {
    this[CalendarEntriesTable.originSource] = origin?.source
    this[CalendarEntriesTable.originSourceId] = origin?.sourceId
    this[CalendarEntriesTable.originTargetType] = origin?.targetType
    this[CalendarEntriesTable.originTargetId] = origin?.targetId
}

internal fun ResultRow.toEntry(participants: List<MemberId>) =
    CalendarEntry(
        id = CalendarEntryId(this[CalendarEntriesTable.id]),
        title = this[CalendarEntriesTable.title],
        emoji = this[CalendarEntriesTable.emoji],
        note = this[CalendarEntriesTable.note],
        schedule =
            Schedule(
                LocalDate.parse(this[CalendarEntriesTable.startDate]),
                this[CalendarEntriesTable.startTime]?.let(LocalTime::parse),
                this[CalendarEntriesTable.endDate]?.let(LocalDate::parse),
                this[CalendarEntriesTable.endTime]?.let(LocalTime::parse),
            ),
        participantIds = participants,
        origin = origin(),
        createdAt = Instant.ofEpochMilli(this[CalendarEntriesTable.createdAt]),
        updatedAt = Instant.ofEpochMilli(this[CalendarEntriesTable.updatedAt]),
    )

private fun ResultRow.origin(): EntryOrigin? {
    val source = this[CalendarEntriesTable.originSource] ?: return null
    return EntryOrigin(
        source = source,
        sourceId = checkNotNull(this[CalendarEntriesTable.originSourceId]),
        targetType = checkNotNull(this[CalendarEntriesTable.originTargetType]),
        targetId = checkNotNull(this[CalendarEntriesTable.originTargetId]),
    )
}
