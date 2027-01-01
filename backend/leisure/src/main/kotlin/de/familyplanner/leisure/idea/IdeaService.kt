package de.familyplanner.leisure.idea

import de.familyplanner.core.error.AppException
import de.familyplanner.core.events.EventNotifier
import de.familyplanner.core.events.dispatchSafely
import de.familyplanner.core.member.Actor
import de.familyplanner.core.time.today
import org.slf4j.LoggerFactory
import java.time.Clock
import java.util.UUID

internal const val IDEA_NOT_FOUND = "Idee nicht gefunden"

/** The idea if [actor] may see it; an invisible idea counts as unknown (404). */
internal suspend fun IdeaRepository.visibleOrThrow(
    actor: Actor,
    id: IdeaId,
): Idea = findById(id)?.takeIf { it.isVisibleTo(actor) } ?: throw AppException.NotFound(IDEA_NOT_FOUND)

/** Creating, reading, changing and deleting ideas (REQ-LEIS-001, -003, -004). */
class IdeaService(
    private val ideas: IdeaRepository,
    private val events: EventNotifier,
    private val clock: Clock,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val log = LoggerFactory.getLogger(IdeaService::class.java)

    suspend fun list(actor: Actor): List<Idea> = ideas.findAll().filter { it.isVisibleTo(actor) }.byPopularity()

    suspend fun get(
        actor: Actor,
        id: IdeaId,
    ): Idea = ideas.visibleOrThrow(actor, id)

    suspend fun create(
        actor: Actor,
        input: IdeaInput,
    ): Idea {
        val clean = validated(input)
        val now = clock.instant()
        val idea =
            Idea(
                id = IdeaId(newId()),
                title = clean.title,
                emoji = clean.emoji,
                note = clean.note,
                link = clean.link,
                setting = clean.setting,
                cost = clean.cost,
                duration = clean.duration,
                status = if (actor.isParent) IdeaStatus.APPROVED else IdeaStatus.PENDING,
                rejectionReason = null,
                authorId = actor.id,
                voterIds = emptyList(),
                createdAt = now,
                updatedAt = now,
                decidedAt = null,
            )
        ideas.create(idea)
        log.info("Idea created: {} by {} status {}", idea.id.value, actor.id.value, idea.status)
        return idea
    }

    /** Parents change any idea; children their own pending or rejected ones, which then wait for approval (again). */
    suspend fun update(
        actor: Actor,
        id: IdeaId,
        input: IdeaInput,
    ): Idea {
        val clean = validated(input)
        val existing = get(actor, id)
        if (!actor.isParent && existing.authorId != actor.id) throw AppException.Forbidden(FOREIGN_IDEA)
        val outcome =
            if (actor.isParent) {
                ideas.updateContent(id, clean, clock.instant())
            } else {
                ideas.resubmit(id, actor.id, clean, clock.instant())
            }
        requireChanged(outcome)
        log.info("Idea updated: {} by {}", id.value, actor.id.value)
        events.dispatchSafely()
        return get(actor, id)
    }

    suspend fun delete(
        actor: Actor,
        id: IdeaId,
    ) {
        val existing = get(actor, id)
        if (!actor.isParent && existing.authorId != actor.id) throw AppException.Forbidden(FOREIGN_IDEA)
        requireDeleted(ideas.delete(id, today(clock), clock.instant()))
        log.info("Idea deleted: {} by {}", id.value, actor.id.value)
        events.dispatchSafely()
    }

    private fun requireDeleted(outcome: IdeaDeletion) {
        when (outcome) {
            IdeaDeletion.NOT_FOUND -> throw AppException.NotFound(IDEA_NOT_FOUND)
            IdeaDeletion.HAS_UPCOMING -> throw AppException.Conflict(HAS_UPCOMING)
            IdeaDeletion.DELETED -> Unit
        }
    }

    private fun requireChanged(outcome: IdeaChange) {
        when (outcome) {
            IdeaChange.NOT_FOUND -> throw AppException.NotFound(IDEA_NOT_FOUND)
            IdeaChange.WRONG_STATE, IdeaChange.STALE -> throw AppException.Conflict(APPROVED_LOCKED)
            IdeaChange.CHANGED -> Unit
        }
    }

    private companion object {
        const val FOREIGN_IDEA = "Nur eigene Ideen oder Eltern"
        const val APPROVED_LOCKED = "Freigegebene Ideen ändern nur Eltern"
        const val HAS_UPCOMING = "Die Idee hat einen eingeplanten Termin. Bitte erst absagen."
    }
}
