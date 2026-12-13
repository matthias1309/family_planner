package de.familyplanner.android.feature.leisure.data

import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.core.ui.schedule.formatClock
import de.familyplanner.android.core.ui.schedule.parseSchedule
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.activity.ActivityStatus
import de.familyplanner.api.model.ActivityInput
import de.familyplanner.api.model.Activity as ApiActivity

/** `null` bei unlesbarem Termin oder unbekanntem Status (Serverfehler). */
internal fun ApiActivity.toDomain(): Activity? {
    val schedule = parseSchedule(startDate, startTime, endDate, endTime) ?: return null
    val parsedStatus = ActivityStatus.entries.firstOrNull { it.name == status.name } ?: return null
    return Activity(id, ideaId, ideaTitle, ideaEmoji, schedule, participantIds, parsedStatus, diaryEntryId)
}

internal fun ScheduleDraft.toActivityInput(): ActivityInput {
    val dates = toSchedule()
    return ActivityInput(
        startDate = dates.startDate.toString(),
        startTime = dates.startTime?.let(::formatClock),
        endDate = dates.endDate?.toString(),
        endTime = dates.endTime?.let(::formatClock),
        participantIds = participantIds,
    )
}
