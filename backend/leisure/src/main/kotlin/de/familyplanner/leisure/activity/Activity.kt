package de.familyplanner.leisure.activity

import de.familyplanner.core.member.MemberId
import de.familyplanner.core.time.SCHEDULE_ORDER
import de.familyplanner.core.time.Schedule
import de.familyplanner.leisure.diary.DiaryEntryId
import de.familyplanner.leisure.idea.IdeaId
import java.time.Instant

@JvmInline
value class ActivityId(
    val value: String,
)

enum class ActivityStatus { PLANNED, CANCELLED }

/** A planned date of an idea; [ideaTitle] and [ideaEmoji] are read from the idea, not stored. */
data class Activity(
    val id: ActivityId,
    val ideaId: IdeaId,
    val ideaTitle: String,
    val ideaEmoji: String,
    val schedule: Schedule,
    val participantIds: List<MemberId>,
    val status: ActivityStatus,
    val createdAt: Instant,
    val updatedAt: Instant,
    val cancelledAt: Instant?,
    val diaryEntryId: DiaryEntryId? = null,
) {
    /** Completed is derived from the diary, not a stored status. */
    val isCompleted: Boolean get() = diaryEntryId != null
}

/** Raw API values; [ActivityService] checks them. */
data class ActivityInput(
    val startDate: String,
    val startTime: String?,
    val endDate: String?,
    val endTime: String?,
    val participantIds: List<String>,
)

/** The checked content of an [ActivityInput]. */
data class ActivityPlan(
    val schedule: Schedule,
    val participantIds: List<MemberId>,
)

fun List<Activity>.chronological(): List<Activity> =
    sortedWith(compareBy<Activity, Schedule>(SCHEDULE_ORDER) { it.schedule }.thenBy { it.id.value })
