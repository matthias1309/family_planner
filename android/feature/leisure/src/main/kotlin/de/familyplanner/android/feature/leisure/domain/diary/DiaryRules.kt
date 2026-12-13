package de.familyplanner.android.feature.leisure.domain.diary

import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.schedule.ScheduleLimits
import de.familyplanner.android.feature.leisure.domain.LeisureLimits
import de.familyplanner.android.feature.leisure.domain.activity.notice.KnownActivity

/** Vorkommende Stimmungen mit Anzahl, in Anzeigereihenfolge. */
fun moodCounts(ratings: List<DiaryRating>): List<Pair<Mood, Int>> =
    Mood.entries
        .map { mood -> mood to ratings.count { it.mood == mood } }
        .filter { (_, count) -> count > 0 }

fun DiaryEntry.ratingOf(memberId: String): DiaryRating? = ratings.firstOrNull { it.memberId == memberId }

/** `null` = gültig (REQ-LEIS-021). */
fun validateRating(
    mood: Mood?,
    comment: String,
): AppError.Validation? =
    when {
        mood == null -> AppError.Validation("Bitte wähle eine Bewertung")
        comment.trim().length > LeisureLimits.RATING_COMMENT_MAX ->
            AppError.Validation("Der Satz darf höchstens ${LeisureLimits.RATING_COMMENT_MAX} Zeichen haben")
        else -> null
    }

/** `null` = gültig (REQ-LEIS-020); Texte wie im Backend. */
fun validateCompletion(participantIds: List<String>): AppError.Validation? =
    when {
        participantIds.isEmpty() -> AppError.Validation("Mindestens eine Person muss teilnehmen")
        participantIds.size > ScheduleLimits.PARTICIPANTS_MAX ->
            AppError.Validation("Höchstens ${ScheduleLimits.PARTICIPANTS_MAX} Personen können teilnehmen")
        else -> null
    }

/** Der Eintrag gehört zu einem Termin, dessen Idee gelöscht wurde und den dieses Gerät nur noch aus [known] kennt. */
fun DiaryEntry.recordsVanished(known: KnownActivity): Boolean =
    activityId == null && title == known.title && emoji == known.emoji && schedule == known.schedule
