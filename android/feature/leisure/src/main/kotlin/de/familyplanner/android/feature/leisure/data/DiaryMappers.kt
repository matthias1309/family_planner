package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.core.data.mapAllOrNull
import de.familyplanner.android.core.ui.schedule.parseSchedule
import de.familyplanner.android.feature.leisure.domain.diary.DiaryEntry
import de.familyplanner.android.feature.leisure.domain.diary.DiaryRating
import de.familyplanner.android.feature.leisure.domain.diary.Mood
import de.familyplanner.api.model.DiaryEntry as ApiDiaryEntry
import de.familyplanner.api.model.DiaryRating as ApiDiaryRating
import de.familyplanner.api.model.Mood as ApiMood

/** `null` bei unlesbarem Termin oder unbekannter Stimmung (Serverfehler). */
internal fun ApiDiaryEntry.toDomain(): DiaryEntry? {
    val schedule = parseSchedule(startDate, startTime, endDate, endTime) ?: return null
    val parsed = ratings.mapAllOrNull { it.toDomain() } ?: return null
    return DiaryEntry(id, activityId, ideaId, title, emoji, schedule, participantIds, parsed)
}

private fun ApiDiaryRating.toDomain(): DiaryRating? =
    Mood.entries.firstOrNull { it.name == mood.name }?.let { DiaryRating(memberId, it, comment) }

internal fun Mood.toApi(): ApiMood = ApiMood.entries.first { it.name == name }
