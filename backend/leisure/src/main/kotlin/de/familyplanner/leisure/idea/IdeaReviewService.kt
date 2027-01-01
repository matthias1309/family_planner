package de.familyplanner.leisure.idea

import de.familyplanner.core.error.AppException
import de.familyplanner.core.error.validatedName
import de.familyplanner.core.member.Actor
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.Instant

/** Parents decide on pending ideas (REQ-LEIS-002). */
class IdeaReviewService(
    private val ideas: IdeaRepository,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(IdeaReviewService::class.java)

    /** [seen] is the `updatedAt` of the idea as the parent saw it, so nothing unreviewed gets published. */
    suspend fun approve(
        actor: Actor,
        id: IdeaId,
        seen: Instant,
    ): Idea {
        requireParent(actor)
        return decide(actor, id, seen, reason = null)
    }

    suspend fun reject(
        actor: Actor,
        id: IdeaId,
        seen: Instant,
        reason: String,
    ): Idea {
        requireParent(actor)
        return decide(actor, id, seen, validatedName(reason, "Begründung", IDEA_REJECTION_REASON_MAX))
    }

    private fun requireParent(actor: Actor) {
        if (!actor.isParent) throw AppException.Forbidden()
    }

    /** A [reason] rejects the idea, none approves it. */
    private suspend fun decide(
        actor: Actor,
        id: IdeaId,
        seen: Instant,
        reason: String?,
    ): Idea {
        val approve = reason == null
        requireDecided(ideas.decide(id, approve, reason, actor.id, clock.instant(), seen))
        log.info("Idea decided: {} approved={} by {}", id.value, approve, actor.id.value)
        return ideas.visibleOrThrow(actor, id)
    }

    private fun requireDecided(outcome: IdeaChange) {
        val failure =
            when (outcome) {
                IdeaChange.NOT_FOUND -> AppException.NotFound(IDEA_NOT_FOUND)
                IdeaChange.WRONG_STATE -> AppException.Conflict("Die Idee ist bereits entschieden")
                IdeaChange.STALE -> AppException.Conflict("Die Idee wurde inzwischen geändert")
                IdeaChange.CHANGED -> null
            }
        if (failure != null) throw failure
    }
}
