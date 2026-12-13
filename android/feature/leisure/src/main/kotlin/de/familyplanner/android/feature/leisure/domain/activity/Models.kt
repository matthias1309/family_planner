package de.familyplanner.android.feature.leisure.domain.activity

import de.familyplanner.android.core.ui.schedule.Schedule
import de.familyplanner.android.core.ui.schedule.ScheduleDraft
import de.familyplanner.android.core.ui.schedule.ScheduleOrder
import de.familyplanner.android.core.ui.schedule.nextSaturday
import de.familyplanner.android.feature.leisure.domain.IdeaDuration
import java.time.LocalDate

enum class ActivityStatus { PLANNED, CANCELLED }

/** Geplanter Termin einer Idee (REQ-LEIS-010). */
data class Activity(
    val id: String,
    val ideaId: String,
    val ideaTitle: String,
    val ideaEmoji: String,
    val schedule: Schedule,
    val participantIds: List<String>,
    val status: ActivityStatus,
    /** Tagebucheintrag, wenn erledigt (REQ-LEIS-020). */
    val diaryEntryId: String? = null,
) {
    val isCompleted: Boolean get() = diaryEntryId != null
}

private val ActivityOrder: Comparator<Activity> =
    Comparator<Activity> { a, b -> ScheduleOrder.compare(a.schedule, b.schedule) }.thenBy { it.id }

private fun List<Activity>.planned() = filter { it.status == ActivityStatus.PLANNED }.sortedWith(ActivityOrder)

/** Je `ideaId` der früheste geplante, noch nicht erledigte Termin (REQ-LEIS-004). */
fun nextActivities(activities: List<Activity>): Map<String, Activity> =
    activities
        .planned()
        .filterNot { it.isCompleted }
        .groupBy { it.ideaId }
        .mapValues { it.value.first() }

fun plannedFor(
    activities: List<Activity>,
    ideaId: String,
): List<Activity> = activities.planned().filter { it.ideaId == ideaId }

/** Vorbelegung beim Einplanen: nächster Samstag, ganztägig, alle; bei „Wochenende“ bis Sonntag. */
fun initialDraft(
    duration: IdeaDuration?,
    today: LocalDate,
    memberIds: List<String>,
): ScheduleDraft {
    val saturday = nextSaturday(today)
    val isWeekend = duration == IdeaDuration.WEEKEND
    return ScheduleDraft(
        startDate = saturday,
        hasEndDate = isWeekend,
        endDate = if (isWeekend) saturday.plusDays(1) else saturday,
        participantIds = memberIds,
    )
}
