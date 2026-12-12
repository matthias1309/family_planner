package de.familyplanner.leisure.idea

import de.familyplanner.core.member.MemberId
import java.time.Instant
import java.time.LocalDate

/** Result of a conditional write on one idea. */
enum class IdeaChange { CHANGED, NOT_FOUND, WRONG_STATE, STALE }

enum class IdeaDeletion { DELETED, NOT_FOUND, HAS_UPCOMING }

interface IdeaRepository {
    /** All ideas with their voters, unsorted. */
    suspend fun findAll(): List<Idea>

    suspend fun findById(id: IdeaId): Idea?

    suspend fun create(idea: Idea)

    /**
     * Parent edit: replaces the content fields in any status; status, author and votes stay. Publishes the planned
     * activities of the idea again, so that the calendar shows the new title and symbol.
     */
    suspend fun updateContent(
        id: IdeaId,
        input: IdeaInput,
        at: Instant,
    ): IdeaChange

    /**
     * Child edit, atomic: only if [author] wrote it and it is PENDING or REJECTED. Replaces the content, sets PENDING and
     * clears the rejection reason and the decision. WRONG_STATE = not the author's or already APPROVED.
     */
    suspend fun resubmit(
        id: IdeaId,
        author: MemberId,
        input: IdeaInput,
        at: Instant,
    ): IdeaChange

    /**
     * PENDING -> APPROVED or REJECTED (with [reason]), atomic: only if the idea's `updatedAt` still is [seen], the version
     * the parent looked at. WRONG_STATE if no longer pending, STALE if it was changed since.
     */
    suspend fun decide(
        id: IdeaId,
        approve: Boolean,
        reason: String?,
        by: MemberId,
        at: Instant,
        seen: Instant,
    ): IdeaChange

    /**
     * Deletes the idea and (cascade) its votes and activities, atomic: HAS_UPCOMING if a planned activity ends [today] or
     * later. Past planned activities are withdrawn from the calendar.
     */
    suspend fun delete(
        id: IdeaId,
        today: LocalDate,
        at: Instant,
    ): IdeaDeletion

    /** Adds the member's vote if the idea is APPROVED (idempotent); WRONG_STATE if not approved. */
    suspend fun addVote(
        id: IdeaId,
        memberId: MemberId,
        at: Instant,
    ): IdeaChange

    /** Removes the member's vote if present (idempotent); NOT_FOUND only if the idea is unknown. */
    suspend fun removeVote(
        id: IdeaId,
        memberId: MemberId,
    ): IdeaChange
}
