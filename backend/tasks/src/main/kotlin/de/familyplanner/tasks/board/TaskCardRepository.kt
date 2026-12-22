package de.familyplanner.tasks.board

import de.familyplanner.core.member.MemberId
import java.time.Instant

interface TaskCardRepository {
    suspend fun createAll(cards: List<TaskCard>)

    suspend fun findById(id: TaskCardId): TaskCard?

    /** Cards not DONE plus DONE cards finished at or after [doneSince]. */
    suspend fun findBoard(doneSince: Instant): List<TaskCard>

    /** DONE cards of one child, newest first. */
    suspend fun findDone(
        memberId: MemberId,
        limit: Int,
    ): List<TaskCard>

    /**
     * Atomically moves the card if its status is in [TaskTransition.from]; on ACCEPT it records
     * [de.familyplanner.core.events.TaskAccepted] in the same transaction (ADR-0016).
     * [reason] is stored on REJECT and cleared on REPORT.
     */
    suspend fun transition(
        id: TaskCardId,
        transition: TaskTransition,
        by: MemberId,
        reason: String?,
        at: Instant,
    ): TransitionOutcome

    /** Deletes the card unless it is DONE ([TransitionOutcome.WRONG_STATUS]). */
    suspend fun remove(id: TaskCardId): TransitionOutcome

    /** Sets or clears the due date unless the card is DONE ([TransitionOutcome.WRONG_STATUS]). */
    suspend fun setDueAt(
        id: TaskCardId,
        dueAt: Instant?,
    ): TransitionOutcome

    /** Sets or clears the note unless the card is DONE or self-assigned ([TransitionOutcome.WRONG_STATUS]). */
    suspend fun setNote(
        id: TaskCardId,
        note: String?,
    ): TransitionOutcome

    /** Deletes the card only if it belongs to [memberId], is self-assigned and still TODO. */
    suspend fun removeOwnSelfAssigned(
        id: TaskCardId,
        memberId: MemberId,
    ): TransitionOutcome
}
