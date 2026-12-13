package de.familyplanner.android.feature.leisure.domain.diary

import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.core.ui.schedule.Schedule
import de.familyplanner.android.feature.leisure.domain.activity.Activity

/** Reihenfolge = Anzeige 😍 🙂 😐 👎. */
enum class Mood { LOVED, LIKED, OKAY, DISLIKED }

data class DiaryRating(
    val memberId: String,
    val mood: Mood,
    val comment: String?,
)

/** Eine erlebte Aktivität (REQ-LEIS-020, REQ-LEIS-023). */
data class DiaryEntry(
    val id: String,
    val activityId: String?,
    val ideaId: String?,
    val title: String,
    val emoji: String,
    val schedule: Schedule,
    val participantIds: List<String>,
    val ratings: List<DiaryRating>,
) {
    /** „Nochmal machen“ braucht die Idee. */
    val canRepeat: Boolean get() = ideaId != null
}

/** [due] nur für Eltern; [dueError] getrennt, damit das Tagebuch trotzdem erscheint. */
data class DiaryBoard(
    val entries: List<DiaryEntry>,
    val due: List<Activity>,
    val dueError: AppError?,
    val members: List<Pair<String, String>>,
)

data class DiaryEntryDetail(
    val entry: DiaryEntry,
    val names: Map<String, String>,
)
