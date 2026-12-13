package de.familyplanner.leisure.diary

import de.familyplanner.core.member.MemberId
import de.familyplanner.leisure.activity.ActivityId
import java.time.Instant
import java.time.LocalDate

sealed interface CompletionOutcome {
    data class Completed(
        val entry: DiaryEntry,
    ) : CompletionOutcome

    data object ActivityNotFound : CompletionOutcome

    data object Cancelled : CompletionOutcome

    data object NotYetHappened : CompletionOutcome

    data object AlreadyCompleted : CompletionOutcome
}

/** What a parent confirms when completing an activity. */
data class Completion(
    val activityId: ActivityId,
    val participantIds: List<MemberId>,
    val by: MemberId,
    val at: Instant,
    val today: LocalDate,
)

/** No diary write records a domain event. */
interface DiaryRepository {
    /** Copies title, symbol and dates, stores the participants and clears the idea's votes — one transaction. */
    suspend fun complete(
        id: DiaryEntryId,
        completion: Completion,
    ): CompletionOutcome

    /** All entries, unsorted; ratings oldest first. */
    suspend fun findAll(): List<DiaryEntry>

    suspend fun findById(id: DiaryEntryId): DiaryEntry?

    /** Inserts or replaces the member's rating; false if the entry does not exist. */
    suspend fun rate(
        id: DiaryEntryId,
        rating: DiaryRating,
    ): Boolean

    /** False if the entry does not exist. The activity becomes open again. */
    suspend fun delete(id: DiaryEntryId): Boolean
}
