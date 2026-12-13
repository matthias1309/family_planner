package de.familyplanner.android.feature.leisure.ui.diary

import androidx.annotation.StringRes
import de.familyplanner.android.feature.leisure.R
import de.familyplanner.android.feature.leisure.domain.diary.DiaryRating
import de.familyplanner.android.feature.leisure.domain.diary.Mood
import de.familyplanner.android.feature.leisure.domain.diary.moodCounts

fun Mood.emoji(): String =
    when (this) {
        Mood.LOVED -> "😍"
        Mood.LIKED -> "🙂"
        Mood.OKAY -> "😐"
        Mood.DISLIKED -> "👎"
    }

/** Für Vorlesefunktionen. */
@StringRes
fun Mood.descriptionRes(): Int =
    when (this) {
        Mood.LOVED -> R.string.leisure_diary_mood_loved
        Mood.LIKED -> R.string.leisure_diary_mood_liked
        Mood.OKAY -> R.string.leisure_diary_mood_okay
        Mood.DISLIKED -> R.string.leisure_diary_mood_disliked
    }

/** „😍 2  🙂 1“; leer ohne Bewertung. */
fun moodSummary(ratings: List<DiaryRating>): String = moodCounts(ratings).joinToString("  ") { (mood, count) -> "${mood.emoji()} $count" }
