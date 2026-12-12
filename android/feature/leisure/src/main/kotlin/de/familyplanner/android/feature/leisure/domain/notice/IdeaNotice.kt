package de.familyplanner.android.feature.leisure.domain.notice

import de.familyplanner.android.feature.leisure.domain.IdeaStatus
import java.time.Instant

sealed interface IdeaNotice {
    val ideaId: String

    data class Proposed(
        override val ideaId: String,
        val authorName: String?,
        val title: String,
        val emoji: String,
    ) : IdeaNotice

    data class Approved(
        override val ideaId: String,
        val title: String,
        val emoji: String,
    ) : IdeaNotice

    data class Rejected(
        override val ideaId: String,
        val title: String,
        val emoji: String,
        val reason: String?,
    ) : IdeaNotice
}

/** Status je sichtbarer Idee beim letzten Abgleich. */
data class IdeaSnapshot(
    val statuses: Map<String, IdeaStatus>,
    val syncedAt: Instant,
)
