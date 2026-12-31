package de.familyplanner.android.feature.meals.ui.recipes

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import de.familyplanner.android.feature.meals.R
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private const val DAYS_PER_WEEK = 7

/** Tage bis eine Woche, danach volle Wochen (REQ-MEAL-090). */
@Composable
internal fun lastPlannedText(
    lastPlannedOn: LocalDate?,
    today: LocalDate,
): String {
    val days =
        lastPlannedOn?.let {
            ChronoUnit.DAYS
                .between(it, today)
                .toInt()
                .coerceAtLeast(0)
        }
    return when {
        days == null -> stringResource(R.string.recipes_never_planned)
        days == 0 -> stringResource(R.string.recipes_planned_today)
        days == 1 -> stringResource(R.string.recipes_planned_yesterday)
        days < DAYS_PER_WEEK -> stringResource(R.string.recipes_planned_days, days)
        else -> (days / DAYS_PER_WEEK).let { pluralStringResource(R.plurals.recipes_planned_weeks, it, it) }
    }
}
