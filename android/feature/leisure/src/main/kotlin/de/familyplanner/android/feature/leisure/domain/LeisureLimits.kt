package de.familyplanner.android.feature.leisure.domain

/** Grenzen wie im Backend (`leisure/idea/Idea.kt`) und das Abgleich-Intervall (ADR-0013). */
object LeisureLimits {
    const val TITLE_MAX = 40
    const val EMOJI_MAX = 16
    const val NOTE_MAX = 500
    const val LINK_MAX = 500
    const val REASON_MAX = 200
    const val RATING_COMMENT_MAX = 200
    const val SYNC_INTERVAL_MINUTES = 30L
}
