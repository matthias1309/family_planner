package de.familyplanner.leisure.fakes

import de.familyplanner.core.member.MemberId
import de.familyplanner.leisure.idea.Idea
import de.familyplanner.leisure.idea.IdeaChange
import de.familyplanner.leisure.idea.IdeaDeletion
import de.familyplanner.leisure.idea.IdeaId
import de.familyplanner.leisure.idea.IdeaInput
import de.familyplanner.leisure.idea.IdeaRepository
import de.familyplanner.leisure.idea.IdeaStatus
import java.time.Instant
import java.time.LocalDate

/** Same rules as the KDoc of [IdeaRepository]; votes live in [Idea.voterIds] in the order they were given. */
class InMemoryIdeaRepository : IdeaRepository {
    private val ideas = mutableMapOf<IdeaId, Idea>()

    /** Set by [InMemoryActivityRepository]; stands for the tables both real repositories share. */
    var activities: InMemoryActivityRepository? = null

    override suspend fun findAll(): List<Idea> = ideas.values.toList()

    override suspend fun findById(id: IdeaId): Idea? = ideas[id]

    override suspend fun create(idea: Idea) {
        ideas[idea.id] = idea
    }

    override suspend fun updateContent(
        id: IdeaId,
        input: IdeaInput,
        at: Instant,
    ): IdeaChange = change(id, { true }) { it.withContent(input, at) }.also { activities?.republish(id, at) }

    override suspend fun resubmit(
        id: IdeaId,
        author: MemberId,
        input: IdeaInput,
        at: Instant,
    ): IdeaChange =
        change(id, { it.authorId == author && it.status != IdeaStatus.APPROVED }) {
            it.withContent(input, at).copy(status = IdeaStatus.PENDING, rejectionReason = null, decidedAt = null)
        }

    override suspend fun decide(
        id: IdeaId,
        approve: Boolean,
        reason: String?,
        by: MemberId,
        at: Instant,
        seen: Instant,
    ): IdeaChange {
        val current = ideas[id]
        if (current != null && current.status == IdeaStatus.PENDING && current.updatedAt != seen) return IdeaChange.STALE
        return change(id, { it.status == IdeaStatus.PENDING }) {
            val status = if (approve) IdeaStatus.APPROVED else IdeaStatus.REJECTED
            it.copy(status = status, rejectionReason = reason, decidedAt = at, updatedAt = at)
        }
    }

    override suspend fun delete(
        id: IdeaId,
        today: LocalDate,
        at: Instant,
    ): IdeaDeletion {
        if (id !in ideas) return IdeaDeletion.NOT_FOUND
        if (activities?.hasUpcoming(id, today) == true) return IdeaDeletion.HAS_UPCOMING
        activities?.removeWithIdea(id, at)
        ideas.remove(id)
        return IdeaDeletion.DELETED
    }

    override suspend fun addVote(
        id: IdeaId,
        memberId: MemberId,
        at: Instant,
    ): IdeaChange =
        change(id, { it.status == IdeaStatus.APPROVED }) {
            if (memberId in it.voterIds) it else it.copy(voterIds = it.voterIds + memberId)
        }

    override suspend fun removeVote(
        id: IdeaId,
        memberId: MemberId,
    ): IdeaChange = change(id, { true }) { it.copy(voterIds = it.voterIds - memberId) }

    fun clearVotes(id: IdeaId) {
        ideas[id]?.let { ideas[id] = it.copy(voterIds = emptyList()) }
    }

    private fun change(
        id: IdeaId,
        allowed: (Idea) -> Boolean,
        update: (Idea) -> Idea,
    ): IdeaChange {
        val idea = ideas[id] ?: return IdeaChange.NOT_FOUND
        if (!allowed(idea)) return IdeaChange.WRONG_STATE
        ideas[id] = update(idea)
        return IdeaChange.CHANGED
    }

    private fun Idea.withContent(
        input: IdeaInput,
        at: Instant,
    ) = copy(
        title = input.title,
        emoji = input.emoji,
        note = input.note,
        link = input.link,
        setting = input.setting,
        cost = input.cost,
        duration = input.duration,
        updatedAt = at,
    )
}
