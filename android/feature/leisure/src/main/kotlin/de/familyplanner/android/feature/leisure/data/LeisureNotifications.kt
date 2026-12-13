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
import de.familyplanner.android.feature.leisure.LeisureSection
import de.familyplanner.android.feature.leisure.R

internal const val CHANNEL_LEISURE = "leisure"

// Je Ziel ein eigener Code, sonst überschrieben sich die Extras der PendingIntents.
private const val OPEN_IDEAS_REQUEST_CODE = 3
private const val OPEN_CALENDAR_REQUEST_CODE = 4

/** Zeigt einen Hinweis aus „Freizeit“; ohne Benachrichtigungs-Berechtigung geschieht nichts. */
internal fun Context.showLeisureNotification(
    id: Int,
    title: String,
    text: String,
    section: LeisureSection,
) {
    if (!canNotify()) return
    val manager = NotificationManagerCompat.from(this)
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL_LEISURE, getString(R.string.leisure_title), NotificationManager.IMPORTANCE_DEFAULT),
    )
    val notification =
        NotificationCompat
            .Builder(this, CHANNEL_LEISURE)
            .setSmallIcon(R.drawable.ic_stat_leisure)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openLeisureIntent(section))
            .build()
    // Die Berechtigung ist oben geprüft (canNotify); Lint erkennt das über die Hilfsfunktion nicht.
    @Suppress("MissingPermission")
    manager.notify(id, notification)
}

private fun Context.canNotify(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun Context.openLeisureIntent(section: LeisureSection): PendingIntent {
    val launch =
        (packageManager.getLaunchIntentForPackage(packageName) ?: Intent())
            .putExtra(LeisureOpenRequests.EXTRA_OPEN_LEISURE, true)
            .putExtra(LeisureOpenRequests.EXTRA_LEISURE_SECTION, section.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    return PendingIntent.getActivity(
        this,
        if (section == LeisureSection.CALENDAR) OPEN_CALENDAR_REQUEST_CODE else OPEN_IDEAS_REQUEST_CODE,
        launch,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
