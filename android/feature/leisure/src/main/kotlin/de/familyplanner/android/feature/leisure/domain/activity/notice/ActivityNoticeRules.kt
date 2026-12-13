package de.familyplanner.android.feature.leisure.domain.activity.notice

import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.activity.ActivityStatus
import java.time.LocalDate

/** Hinweise an Teilnehmende (REQ-LEIS-011). Ohne [previous] keine (Basislinie, ADR-0013 Nr. 5). */
fun activityNotices(
    memberId: String,
    previous: ActivitySnapshot?,
    current: List<Activity>,
    today: LocalDate,
): List<ActivityNotice> {
    if (previous == null) return emptyList()
    val changed = current.mapNotNull { noticeFor(memberId, previous.activities[it.id], it, today) }
    val seen = current.map { it.id }.toSet()
    // Ein kommender Termin, der fehlt, ist abgesagt (die Idee wurde danach gelöscht).
    val vanished =
        previous.activities
            .filter { (id, known) -> id !in seen && known.isParticipant && known.schedule.isUpcoming(today) }
            .map { (id, known) -> ActivityNotice(id, ActivityNoticeKind.CANCELLED, known.title, known.emoji, known.schedule) }
    return changed + vanished
}

private fun noticeFor(
    memberId: String,
    known: KnownActivity?,
    activity: Activity,
    today: LocalDate,
): ActivityNotice? {
    val isParticipant = memberId in activity.participantIds
    val wasParticipant = known?.isParticipant == true
    val kind =
        when {
            activity.status == ActivityStatus.CANCELLED -> ActivityNoticeKind.CANCELLED.takeIf { wasParticipant }
            !isParticipant -> ActivityNoticeKind.REMOVED.takeIf { wasParticipant }
            // Nachträglich eingetragene Vergangenheit ist keine Neuigkeit.
            !wasParticipant -> ActivityNoticeKind.PLANNED.takeIf { activity.schedule.isUpcoming(today) }
            else -> ActivityNoticeKind.RESCHEDULED.takeIf { known?.schedule != activity.schedule }
        } ?: return null
    return ActivityNotice(activity.id, kind, activity.ideaTitle, activity.ideaEmoji, activity.schedule)
}
