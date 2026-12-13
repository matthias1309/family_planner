package de.familyplanner.android.feature.leisure.data

import android.content.Context
import de.familyplanner.android.core.ui.notification.NotificationIds
import de.familyplanner.android.core.ui.schedule.formatSchedule
import de.familyplanner.android.feature.leisure.LeisureSection
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.activity.ActivityNotifier
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivityNotice
import de.familyplanner.android.feature.leisure.domain.activity.notice.ActivityNoticeKind

/** Zeigt Termin-Hinweise (REQ-LEIS-011); Tippen öffnet den Kalender. */
class AndroidActivityNotifier(
    private val context: Context,
) : ActivityNotifier {
    override fun announce(notice: ActivityNotice) {
        val titleRes =
            when (notice.kind) {
                ActivityNoticeKind.PLANNED -> R.string.leisure_activity_planned
                ActivityNoticeKind.RESCHEDULED -> R.string.leisure_activity_rescheduled
                ActivityNoticeKind.CANCELLED -> R.string.leisure_activity_cancelled
                ActivityNoticeKind.REMOVED -> R.string.leisure_activity_removed
            }
        context.showLeisureNotification(
            id = NotificationIds.LEISURE_ACTIVITY_BASE + (notice.activityId.hashCode() and NotificationIds.WINDOW_MASK),
            title = context.getString(titleRes, "${notice.emoji} ${notice.title}"),
            text = formatSchedule(notice.schedule),
            section = LeisureSection.CALENDAR,
        )
    }
}
