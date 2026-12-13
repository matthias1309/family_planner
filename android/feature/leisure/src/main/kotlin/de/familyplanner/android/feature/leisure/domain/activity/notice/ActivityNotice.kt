package de.familyplanner.android.feature.leisure.domain.activity.notice

import de.familyplanner.android.core.ui.schedule.Schedule

enum class ActivityNoticeKind { PLANNED, RESCHEDULED, CANCELLED, REMOVED }

data class ActivityNotice(
    val activityId: String,
    val kind: ActivityNoticeKind,
    val title: String,
    val emoji: String,
    val schedule: Schedule,
)

/** Was dieses Gerät über einen geplanten Termin weiß (ADR-0013). */
data class KnownActivity(
    val title: String,
    val emoji: String,
    val schedule: Schedule,
    val isParticipant: Boolean,
    val isCompleted: Boolean = false,
)

/** Nur geplante Termine, auch ohne mich, damit „hinzugefügt“ erkannt wird. */
data class ActivitySnapshot(
    val activities: Map<String, KnownActivity>,
)
