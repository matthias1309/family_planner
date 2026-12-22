package de.familyplanner.tasks.board

import de.familyplanner.core.error.AppException
import org.slf4j.LoggerFactory

/** Parents change the note of an assigned card until it is accepted (REQ-TASK-029). */
class NoteService(
    private val cards: TaskCardRepository,
) {
    private val log = LoggerFactory.getLogger(NoteService::class.java)

    /** Sets, changes or (with `null` or blank) clears the note. */
    suspend fun setNote(
        id: TaskCardId,
        note: String?,
    ): TaskCard {
        val valid = validatedNote(note)
        if (requireCard(id).selfAssigned) throw AppException.Conflict("Selbst genommene Aufgaben haben keine Notiz")
        requireApplied(cards.setNote(id, valid), CARD_FROZEN)
        log.info("Task card note changed: {}", id.value)
        return requireCard(id)
    }

    private suspend fun requireCard(id: TaskCardId): TaskCard = cards.findById(id) ?: throw AppException.NotFound(CARD_NOT_FOUND)
}
