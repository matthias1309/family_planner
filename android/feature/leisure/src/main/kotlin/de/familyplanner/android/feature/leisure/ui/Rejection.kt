package de.familyplanner.android.feature.leisure.ui

import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.LeisureLimits
import de.familyplanner.android.feature.leisure.domain.takeWhole

/** Offener Ablehnen-Dialog; [idea] ist der Stand, den der Elternteil gesehen hat. */
data class Rejection(
    val idea: Idea,
    val reason: String = "",
    val error: AppError? = null,
) {
    fun withReason(text: String) = copy(reason = text.takeWhole(LeisureLimits.REASON_MAX), error = null)
}
