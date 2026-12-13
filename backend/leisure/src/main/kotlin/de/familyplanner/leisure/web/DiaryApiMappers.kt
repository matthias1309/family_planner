package de.familyplanner.leisure.web

import de.familyplanner.core.time.formatTime
import de.familyplanner.leisure.diary.DiaryEntry
import de.familyplanner.leisure.diary.DiaryRating
import de.familyplanner.api.model.DiaryEntry as ApiDiaryEntry
import de.familyplanner.api.model.DiaryRating as ApiDiaryRating
import de.familyplanner.api.model.Mood as ApiMood

fun DiaryEntry.toApi() =
    ApiDiaryEntry(
        id = id.value,
        activityId = activityId?.value,
        ideaId = ideaId?.value,
        title = title,
        emoji = emoji,
        startDate = schedule.startDate.toString(),
        startTime = schedule.startTime?.let(::formatTime),
        endDate = schedule.endDate?.toString(),
        endTime = schedule.endTime?.let(::formatTime),
        participantIds = participantIds.map { it.value },
        ratings = ratings.map { it.toApi() },
        completedBy = completedBy?.value,
        completedAt = completedAt.toString(),
    )

private fun DiaryRating.toApi() =
    ApiDiaryRating(
        memberId = memberId.value,
        mood = ApiMood.valueOf(mood.name),
        comment = comment,
        ratedAt = ratedAt.toString(),
    )
