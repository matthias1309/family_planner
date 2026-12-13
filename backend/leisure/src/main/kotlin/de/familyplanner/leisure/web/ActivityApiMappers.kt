package de.familyplanner.leisure.web

import de.familyplanner.core.time.formatTime
import de.familyplanner.leisure.activity.Activity
import de.familyplanner.leisure.activity.ActivityInput
import de.familyplanner.api.model.Activity as ApiActivity
import de.familyplanner.api.model.ActivityInput as ApiActivityInput
import de.familyplanner.api.model.ActivityStatus as ApiActivityStatus

fun ApiActivityInput.toInput() =
    ActivityInput(
        startDate = startDate,
        startTime = startTime,
        endDate = endDate,
        endTime = endTime,
        participantIds = participantIds,
    )

fun Activity.toApi() =
    ApiActivity(
        id = id.value,
        ideaId = ideaId.value,
        ideaTitle = ideaTitle,
        ideaEmoji = ideaEmoji,
        startDate = schedule.startDate.toString(),
        startTime = schedule.startTime?.let(::formatTime),
        endDate = schedule.endDate?.toString(),
        endTime = schedule.endTime?.let(::formatTime),
        participantIds = participantIds.map { it.value },
        status = ApiActivityStatus.valueOf(status.name),
        createdAt = createdAt.toString(),
        updatedAt = updatedAt.toString(),
        cancelledAt = cancelledAt?.toString(),
        diaryEntryId = diaryEntryId?.value,
    )
