package de.familyplanner.android.feature.leisure.domain.notice

import de.familyplanner.android.feature.leisure.domain.Idea
import de.familyplanner.android.feature.leisure.domain.IdeaStatus

/** Ohne [previous] keine Hinweise (Basislinie, ADR-0013 Nr. 5). */
fun ideaNotices(
    isParent: Boolean,
    memberId: String,
    previous: IdeaSnapshot?,
    current: List<Idea>,
    names: Map<String, String>,
): List<IdeaNotice> {
    if (previous == null) return emptyList()
    return if (isParent) {
        current
            .filter { it.status == IdeaStatus.PENDING && it.authorId != memberId }
            .filter { previous.statuses[it.id] != IdeaStatus.PENDING }
            .map { IdeaNotice.Proposed(it.id, names[it.authorId], it.title, it.emoji) }
    } else {
        current.filter { it.authorId == memberId }.mapNotNull { decisionNotice(previous, it) }
    }
}

// Auch melden, wenn Anlegen und Entscheiden zwischen zwei Abgleichen lagen.
private fun decisionNotice(
    previous: IdeaSnapshot,
    idea: Idea,
): IdeaNotice? {
    val before = previous.statuses[idea.id]
    val decidedSinceSync = before == null && idea.decidedAt?.isAfter(previous.syncedAt) == true
    if (before != IdeaStatus.PENDING && !decidedSinceSync) return null
    return when (idea.status) {
        IdeaStatus.APPROVED -> IdeaNotice.Approved(idea.id, idea.title, idea.emoji)
        IdeaStatus.REJECTED -> IdeaNotice.Rejected(idea.id, idea.title, idea.emoji, idea.rejectionReason)
        IdeaStatus.PENDING -> null
    }
}
