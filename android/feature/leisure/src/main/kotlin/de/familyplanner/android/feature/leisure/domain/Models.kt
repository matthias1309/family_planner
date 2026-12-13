package de.familyplanner.android.feature.leisure.domain

import de.familyplanner.android.core.data.AppError
import de.familyplanner.android.feature.leisure.domain.activity.Activity
import java.time.Instant

enum class IdeaStatus { PENDING, APPROVED, REJECTED }

enum class IdeaSetting { INDOOR, OUTDOOR, EITHER }

enum class IdeaCost { FREE, LOW, HIGH }

enum class IdeaDuration { SHORT, HALF_DAY, FULL_DAY, WEEKEND }

/**
 * Freizeit-Idee (REQ-LEIS-001). [version] ist `updatedAt` des Servers als Originaltext;
 * Freigeben/Ablehnen schicken ihn unverändert zurück (409 bei Abweichung).
 */
data class Idea(
    val id: String,
    val title: String,
    val emoji: String,
    val note: String?,
    val link: String?,
    val setting: IdeaSetting?,
    val cost: IdeaCost?,
    val duration: IdeaDuration?,
    val status: IdeaStatus,
    val rejectionReason: String?,
    val authorId: String,
    val voterIds: List<String>,
    val createdAt: Instant,
    val version: String,
    val decidedAt: Instant?,
)

/** Formularstand; [ideaId] `null` = neu. */
data class IdeaDraft(
    val ideaId: String? = null,
    val title: String = "",
    val emoji: String = "",
    val note: String = "",
    val link: String = "",
    val setting: IdeaSetting? = null,
    val cost: IdeaCost? = null,
    val duration: IdeaDuration? = null,
) {
    val canSubmit: Boolean get() = validateIdea(this) == null

    companion object {
        fun of(idea: Idea) =
            IdeaDraft(
                ideaId = idea.id,
                title = idea.title,
                emoji = idea.emoji,
                note = idea.note.orEmpty(),
                link = idea.link.orEmpty(),
                setting = idea.setting,
                cost = idea.cost,
                duration = idea.duration,
            )
    }
}

/** Je Eigenschaft `null` = alle (REQ-LEIS-004). */
data class IdeaFilter(
    val setting: IdeaSetting? = null,
    val cost: IdeaCost? = null,
    val duration: IdeaDuration? = null,
) {
    val isActive: Boolean get() = setting != null || cost != null || duration != null
}

/** Ideenliste mit Namen (memberId → Name). */
data class IdeaBoard(
    val ideas: List<Idea>,
    val names: Map<String, String>,
    /** Nächster geplanter Termin je `ideaId` (REQ-LEIS-004). */
    val nextActivities: Map<String, Activity> = emptyMap(),
)

data class IdeaDetail(
    val idea: Idea,
    val names: Map<String, String>,
    /** Kommende geplante Termine dieser Idee, der früheste zuerst. */
    val activities: List<Activity> = emptyList(),
    /** Gesetzt, wenn die Termine nicht geladen werden konnten; eine leere Liste heißt dann nichts. */
    val activitiesError: AppError? = null,
)
