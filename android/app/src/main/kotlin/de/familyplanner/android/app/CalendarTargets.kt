package de.familyplanner.android.app

import androidx.navigation.NavHostController
import de.familyplanner.android.feature.calendar.domain.EntryOrigin
import de.familyplanner.android.feature.leisure.IdeaDetailRoute

internal const val TARGET_LEISURE_IDEA = "leisure.idea"

/** Ziel eines Kalendereintrags aus einer Quelle (ADR-0022); `null` = unbekannt, der Kalender zeigt dann das Detail. */
internal fun calendarTarget(origin: EntryOrigin): Any? =
    when (origin.targetType) {
        TARGET_LEISURE_IDEA -> IdeaDetailRoute(origin.targetId)
        else -> null
    }

fun NavHostController.openCalendarTarget(origin: EntryOrigin): Boolean {
    val route = calendarTarget(origin) ?: return false
    navigate(route)
    return true
}
