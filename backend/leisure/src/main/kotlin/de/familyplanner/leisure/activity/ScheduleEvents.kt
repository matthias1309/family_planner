package de.familyplanner.leisure.activity

import de.familyplanner.core.events.ScheduledEntryPublished
import de.familyplanner.core.events.ScheduledEntryWithdrawn
import de.familyplanner.core.time.formatTime
import java.time.Instant

const val LEISURE_SOURCE = "leisure"

/** Where a calendar entry of an activity leads back to (ADR-0022). */
const val IDEA_TARGET = "leisure.idea"

fun Activity.published(at: Instant) =
    ScheduledEntryPublished(
        source = LEISURE_SOURCE,
        sourceId = id.value,
        targetType = IDEA_TARGET,
        targetId = ideaId.value,
        title = ideaTitle,
        emoji = ideaEmoji,
        startDate = schedule.startDate.toString(),
        startTime = schedule.startTime?.let(::formatTime),
        endDate = schedule.endDate?.toString(),
        endTime = schedule.endTime?.let(::formatTime),
        participantIds = participantIds.map { it.value },
        publishedAt = at.toEpochMilli(),
    )

fun ActivityId.withdrawn(at: Instant) = ScheduledEntryWithdrawn(LEISURE_SOURCE, value, at.toEpochMilli())
