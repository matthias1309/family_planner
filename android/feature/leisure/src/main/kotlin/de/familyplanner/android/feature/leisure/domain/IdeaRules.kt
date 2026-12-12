package de.familyplanner.android.feature.leisure.domain

/** Wer was darf — spiegelt docs/03-design/leisure.md „Rechte“; der Server bleibt maßgeblich. */
fun Idea.canEdit(
    memberId: String,
    isParent: Boolean,
) = isParent || (authorId == memberId && status != IdeaStatus.APPROVED)

fun Idea.canDelete(
    memberId: String,
    isParent: Boolean,
) = isParent || authorId == memberId

fun Idea.canReview(isParent: Boolean) = isParent && status == IdeaStatus.PENDING

fun Idea.canVote() = status == IdeaStatus.APPROVED

fun Idea.hasVoted(memberId: String) = memberId in voterIds

/** „egal“ passt drinnen wie draußen; ohne Angabe fällt die Idee bei aktivem Filter heraus (REQ-LEIS-004). */
fun Idea.matches(filter: IdeaFilter): Boolean =
    (filter.setting == null || setting == filter.setting || setting == IdeaSetting.EITHER) &&
        (filter.cost == null || cost == filter.cost) &&
        (filter.duration == null || duration == filter.duration)

/** Wie im Backend: freigegebene nach 👍, dann neueste, dann `id`; danach wartende, dann abgelehnte. */
fun List<Idea>.byPopularity(): List<Idea> =
    sortedWith(
        compareBy<Idea> { it.status.listRank() }
            .thenByDescending { if (it.status == IdeaStatus.APPROVED) it.voterIds.size else 0 }
            .thenByDescending { it.createdAt }
            .thenBy { it.id },
    )

private fun IdeaStatus.listRank() =
    when (this) {
        IdeaStatus.APPROVED -> 0
        IdeaStatus.PENDING -> 1
        IdeaStatus.REJECTED -> 2
    }

data class IdeaSections(
    val pending: List<Idea>,
    val mine: List<Idea>,
    val approved: List<Idea>,
    val rejected: List<Idea>,
)

/**
 * Eltern sehen alle wartenden und abgelehnten Ideen, Kinder ihre eigenen Vorschläge.
 * Der Filter gilt nur für freigegebene Ideen, damit nichts Wartendes übersehen wird.
 */
fun ideaSections(
    ideas: List<Idea>,
    memberId: String,
    isParent: Boolean,
    filter: IdeaFilter,
): IdeaSections {
    val open = ideas.filter { it.status != IdeaStatus.APPROVED }
    return IdeaSections(
        pending = if (isParent) open.filter { it.status == IdeaStatus.PENDING } else emptyList(),
        mine = if (isParent) emptyList() else open.filter { it.authorId == memberId },
        approved = ideas.filter { it.status == IdeaStatus.APPROVED && it.matches(filter) },
        rejected = if (isParent) open.filter { it.status == IdeaStatus.REJECTED } else emptyList(),
    )
}

/** Zahl wartender Ideen für die Leiste. */
fun pendingCount(statuses: Map<String, IdeaStatus>): Int = statuses.values.count { it == IdeaStatus.PENDING }
