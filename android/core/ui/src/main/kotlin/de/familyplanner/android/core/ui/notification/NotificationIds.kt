package de.familyplanner.android.core.ui.notification

/**
 * Zentrale Benachrichtigungs-IDs aller Bereiche. Jeder Bereich ist ein Fenster
 * `Basis..Basis + WINDOW_MASK`; die Fenster dürfen sich nicht überlappen.
 */
object NotificationIds {
    const val WINDOW_MASK = 0xFFFF

    const val MEAL_REMINDER = 1
    const val MEAL_STATUS_BASE = 1_000
    const val TASK_BASE = 100_000
    const val TASK_REMINDER_BASE = 200_000
    const val LEISURE_BASE = 300_000
    const val REWARD_BASE = 400_000
    const val LEISURE_ACTIVITY_BASE = 500_000

    val occupied: List<IntRange> =
        listOf(
            MEAL_REMINDER..MEAL_REMINDER,
            window(MEAL_STATUS_BASE),
            window(TASK_BASE),
            window(TASK_REMINDER_BASE),
            window(LEISURE_BASE),
            window(REWARD_BASE),
            window(LEISURE_ACTIVITY_BASE),
        )

    private fun window(base: Int): IntRange = base..base + WINDOW_MASK
}
