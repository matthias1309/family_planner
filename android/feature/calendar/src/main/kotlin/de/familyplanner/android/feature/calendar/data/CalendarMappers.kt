package de.familyplanner.android.feature.calendar.data

import de.familyplanner.android.core.ui.schedule.formatClock
import de.familyplanner.android.core.ui.schedule.parseSchedule
import de.familyplanner.android.feature.calendar.domain.CalendarEntry
import de.familyplanner.android.feature.calendar.domain.EntryDraft
import de.familyplanner.android.feature.calendar.domain.EntryOrigin
import de.familyplanner.api.model.CalendarEntryInput
import de.familyplanner.api.model.CalendarEntry as ApiCalendarEntry

/** `null` bei unlesbarem Datum oder unlesbarer Uhrzeit (Serverfehler). */
internal fun ApiCalendarEntry.toDomain(): CalendarEntry? {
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

internal fun EntryDraft.toInput(): CalendarEntryInput {
    val dates = schedule.toSchedule()
    return CalendarEntryInput(
        title = title,
        emoji = emoji.ifEmpty { null },
        note = note.ifEmpty { null },
        startDate = dates.startDate.toString(),
        startTime = dates.startTime?.let(::formatClock),
        endDate = dates.endDate?.toString(),
        endTime = dates.endTime?.let(::formatClock),
        participantIds = schedule.participantIds,
    )
}
