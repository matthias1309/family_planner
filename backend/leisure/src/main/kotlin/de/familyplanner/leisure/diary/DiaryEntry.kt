package de.familyplanner.leisure.diary

import de.familyplanner.core.error.AppException
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.time.Schedule
import de.familyplanner.leisure.activity.Activity
import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.activity.ActivityStatus
import de.familyplanner.leisure.idea.IdeaId
import java.time.Instant
import java.time.LocalDate

@JvmInline
value class DiaryEntryId(
    val value: String,
)

enum class Mood { LOVED, LIKED, OKAY, DISLIKED }

data class DiaryRating(
    val memberId: MemberId,
    val mood: Mood,
    val comment: String?,
    val ratedAt: Instant,
)

/** A completed activity; title, symbol and dates are copies, so the entry outlives its idea and activity. */
data class DiaryEntry(
    val id: DiaryEntryId,
    val activityId: ActivityId?,
    val ideaId: IdeaId?,
    val title: String,
    val emoji: String,
    val schedule: Schedule,
    val participantIds: List<MemberId>,
    val ratings: List<DiaryRating>,
    val completedBy: MemberId?,
    val completedAt: Instant,
)

/** Why this activity cannot be completed on [today], or null (REQ-LEIS-020). */
fun Activity.completionBlocker(today: LocalDate): CompletionOutcome? =
    when {
        status == ActivityStatus.CANCELLED -> CompletionOutcome.Cancelled
        isCompleted -> CompletionOutcome.AlreadyCompleted
        schedule.startDate.isAfter(today) -> CompletionOutcome.NotYetHappened
        else -> null
    }

fun List<DiaryEntry>.newestFirst(): List<DiaryEntry> =
    sortedWith(
        compareByDescending<DiaryEntry> { it.schedule.startDate }
            .thenByDescending { it.completedAt }
            .thenBy { it.id.value },
    )

const val COMMENT_MAX = 200

/** Trimmed comment, blank -> null; longer than [COMMENT_MAX] -> [AppException.Validation]. */
fun normalizedComment(raw: String?): String? {
    val comment = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (comment.length > COMMENT_MAX) throw AppException.Validation("Der Kommentar ist zu lang")
    return comment
}
