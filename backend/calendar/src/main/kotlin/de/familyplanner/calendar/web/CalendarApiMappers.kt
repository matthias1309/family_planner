package de.familyplanner.calendar.web

import de.familyplanner.calendar.entry.Actor
import de.familyplanner.calendar.entry.CalendarEntry
import de.familyplanner.calendar.entry.CalendarEntryInput
import de.familyplanner.calendar.entry.EntryOrigin
import de.familyplanner.core.auth.DevicePrincipal
import de.familyplanner.core.time.formatTime
import de.familyplanner.api.model.CalendarEntry as ApiCalendarEntry
import de.familyplanner.api.model.CalendarEntryInput as ApiCalendarEntryInput
import de.familyplanner.api.model.CalendarEntryOrigin as ApiCalendarEntryOrigin

fun DevicePrincipal.toActor() = Actor(memberId, role)

fun ApiCalendarEntryInput.toInput() =
    CalendarEntryInput(
        title = title,
        emoji = emoji,
        note = note,
        startDate = startDate,
        startTime = startTime,
        endDate = endDate,
        endTime = endTime,
        participantIds = participantIds,
    )

fun CalendarEntry.toApi() =
    ApiCalendarEntry(
        id = id.value,
        title = title,
        emoji = emoji,
        note = note,
        startDate = schedule.startDate.toString(),
        startTime = schedule.startTime?.let(::formatTime),
        endDate = schedule.endDate?.toString(),
        endTime = schedule.endTime?.let(::formatTime),
        participantIds = participantIds.map { it.value },
        origin = origin?.toApi(),
        createdAt = createdAt.toString(),
        updatedAt = updatedAt.toString(),
    )

private fun EntryOrigin.toApi() = ApiCalendarEntryOrigin(source, sourceId, targetType, targetId)
