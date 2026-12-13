package de.familyplanner.android.feature.leisure.domain.activity.notice

import de.familyplanner.android.feature.leisure.domain.activity.Activity
import de.familyplanner.android.feature.leisure.domain.activity.ActivityStatus
import java.time.LocalDate

/** Bekannte, kommende Termine mit mir, die fehlen: Kandidaten für „abgesagt“. Erledigte zählen nicht. */
fun vanishedActivities(
    previous: ActivitySnapshot?,
    current: List<Activity>,
    today: LocalDate,
): Map<String, KnownActivity> {
    val seen = current.map { it.id }.toSet()
    return previous?.activities.orEmpty().filter { (id, known) ->
        id !in seen && known.isParticipant && !known.isCompleted && known.schedule.isUpcoming(today)
    }
}

/**
 * Hinweise an Teilnehmende (REQ-LEIS-011). Ohne [previous] keine (Basislinie, ADR-0013 Nr. 5).
 * [completedElsewhere]: verschwundene Termine, zu denen es einen Tagebucheintrag gibt (REQ-LEIS-020).
 */
fun activityNotices(
    memberId: String,
    previous: ActivitySnapshot?,
    current: List<Activity>,
    today: LocalDate,
    completedElsewhere: Set<String> = emptySet(),
): List<ActivityNotice> {
    if (previous == null) return emptyList()
    val changed = current.mapNotNull { noticeFor(memberId, previous.activities[it.id], it, today) }
    // Ein kommender Termin, der fehlt, ist abgesagt (die Idee wurde danach gelöscht).
    val vanished =
        (vanishedActivities(previous, current, today) - completedElsewhere)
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
            activity.isCompleted -> null
            activity.status == ActivityStatus.CANCELLED -> ActivityNoticeKind.CANCELLED.takeIf { wasParticipant }
            !isParticipant -> ActivityNoticeKind.REMOVED.takeIf { wasParticipant }
            // Nachträglich eingetragene Vergangenheit ist keine Neuigkeit.
            !wasParticipant -> ActivityNoticeKind.PLANNED.takeIf { activity.schedule.isUpcoming(today) }
            else -> ActivityNoticeKind.RESCHEDULED.takeIf { known?.schedule != activity.schedule }
        } ?: return null
    return ActivityNotice(activity.id, kind, activity.ideaTitle, activity.ideaEmoji, activity.schedule)
}
