package de.familyplanner.android.feature.leisure.data

import android.content.Context
import de.familyplanner.android.core.ui.notification.NotificationIds
import de.familyplanner.android.feature.leisure.LeisureSection
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.IdeaNotifier
import de.familyplanner.android.feature.leisure.domain.notice.IdeaNotice

/** Zeigt Ideen-Hinweise; ohne Benachrichtigungs-Berechtigung geschieht nichts. */
class AndroidIdeaNotifier(
    private val context: Context,
) : IdeaNotifier {
    override fun announce(notice: IdeaNotice) {
        val (title, text) =
            when (notice) {
                is IdeaNotice.Proposed ->
                    context.getString(
                        R.string.leisure_notice_proposed_title,
                        notice.authorName ?: context.getString(R.string.leisure_notice_someone),
                        "${notice.emoji} ${notice.title}",
                    ) to context.getString(R.string.leisure_notice_proposed_text)
                is IdeaNotice.Approved ->
                    context.getString(R.string.leisure_notice_approved_title, "${notice.emoji} ${notice.title}") to
                        context.getString(R.string.leisure_notice_approved_text)
                is IdeaNotice.Rejected ->
                    context.getString(R.string.leisure_notice_rejected_title, "${notice.emoji} ${notice.title}") to
                        (notice.reason ?: context.getString(R.string.leisure_notice_rejected_text))
            }
        val id = NotificationIds.LEISURE_BASE + (notice.ideaId.hashCode() and NotificationIds.WINDOW_MASK)
        context.showLeisureNotification(id, title, text, LeisureSection.IDEAS)
    }
}
