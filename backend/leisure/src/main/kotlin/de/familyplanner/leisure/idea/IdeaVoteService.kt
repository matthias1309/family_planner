package de.familyplanner.leisure.idea

import de.familyplanner.core.error.AppException
import de.familyplanner.core.member.Actor
import org.slf4j.LoggerFactory
import java.time.Clock

/** Every member can support visible, approved ideas with one thumbs-up (REQ-LEIS-005). */
class IdeaVoteService(
    private val ideas: IdeaRepository,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(IdeaVoteService::class.java)

    suspend fun vote(
        actor: Actor,
        id: IdeaId,
    ): Idea {
        ideas.visibleOrThrow(actor, id)
        when (ideas.addVote(id, actor.id, clock.instant())) {
            IdeaChange.NOT_FOUND -> throw AppException.NotFound(IDEA_NOT_FOUND)
            IdeaChange.WRONG_STATE, IdeaChange.STALE -> throw AppException.Conflict("Nur freigegebene Ideen können unterstützt werden")
            IdeaChange.CHANGED -> log.info("Idea voted: {} by {}", id.value, actor.id.value)
        }
        return ideas.visibleOrThrow(actor, id)
    }

    suspend fun unvote(
        actor: Actor,
        id: IdeaId,
    ): Idea {
        ideas.visibleOrThrow(actor, id)
        if (ideas.removeVote(id, actor.id) == IdeaChange.NOT_FOUND) throw AppException.NotFound(IDEA_NOT_FOUND)
        log.info("Idea vote removed: {} by {}", id.value, actor.id.value)
        return ideas.visibleOrThrow(actor, id)
    }
}
