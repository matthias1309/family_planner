package de.familyplanner.android.feature.leisure.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.familyplanner.android.feature.leisure.LeisureOpenRequests
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.IdeaNotifier
import de.familyplanner.android.feature.leisure.domain.notice.IdeaNotice

internal const val CHANNEL_LEISURE = "leisure"

// Eigener Bereich: 200_000 ist bereits von Aufgaben-Erinnerungen und Belohnungen belegt.
internal const val IDEA_ID_BASE = 300_000
private const val IDEA_ID_MASK = 0xFFFF
private const val OPEN_LEISURE_REQUEST_CODE = 3

/** Zeigt Ideen-Hinweise; ohne Benachrichtigungs-Berechtigung geschieht nichts. */
class AndroidIdeaNotifier(
    private val context: Context,
) : IdeaNotifier {
    private val manager = NotificationManagerCompat.from(context)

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
        show(IDEA_ID_BASE + (notice.ideaId.hashCode() and IDEA_ID_MASK), title, text)
    }

    private fun show(
        id: Int,
        title: String,
        text: String,
    ) {
        if (!canNotify()) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_LEISURE, context.getString(R.string.leisure_title), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_LEISURE)
                .setSmallIcon(R.drawable.ic_stat_leisure)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(openLeisureIntent())
                .build()
        // Die Berechtigung ist oben geprüft (canNotify); Lint erkennt das über die Hilfsfunktion nicht.
        @Suppress("MissingPermission")
        manager.notify(id, notification)
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openLeisureIntent(): PendingIntent {
        val launch =
            (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent())
                .putExtra(LeisureOpenRequests.EXTRA_OPEN_LEISURE, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context,
            OPEN_LEISURE_REQUEST_CODE,
            launch,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
