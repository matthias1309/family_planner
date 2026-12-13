package de.familyplanner.leisure.diary

import de.familyplanner.core.error.AppException
import de.familyplanner.core.member.MemberRepository
import de.familyplanner.core.member.validatedParticipants
import de.familyplanner.core.time.today
import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.idea.Actor
import org.slf4j.LoggerFactory
import java.time.Clock
import java.util.UUID

/** Diary of completed activities (REQ-LEIS-020, -021, -023). Order of checks: role, input, existence, state. */
class DiaryService(
    private val diary: DiaryRepository,
    private val members: MemberRepository,
    private val clock: Clock,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val log = LoggerFactory.getLogger(DiaryService::class.java)

    suspend fun complete(
        actor: Actor,
        activityId: ActivityId,
        participantIds: List<String>,
    ): DiaryEntry {
        requireParent(actor)
        val participants = validatedParticipants(participantIds, members)
        val completion = Completion(activityId, participants, actor.id, clock.instant(), today(clock))
        val entry = diary.complete(DiaryEntryId(newId()), completion).entryOrThrow()
        log.info("Diary entry created: {} activity {} by {}", entry.id.value, activityId.value, actor.id.value)
        return entry
    }

    private fun CompletionOutcome.entryOrThrow(): DiaryEntry {
        val failure =
            when (this) {
                is CompletionOutcome.Completed -> return entry
                CompletionOutcome.ActivityNotFound -> AppException.NotFound(ACTIVITY_NOT_FOUND)
                CompletionOutcome.Cancelled -> AppException.Conflict(CANCELLED)
                CompletionOutcome.NotYetHappened -> AppException.Conflict(NOT_YET_HAPPENED)
                CompletionOutcome.AlreadyCompleted -> AppException.Conflict(ALREADY_COMPLETED)
            }
        throw failure
    }

    suspend fun list(): List<DiaryEntry> = diary.findAll().newestFirst()

    suspend fun get(id: DiaryEntryId): DiaryEntry = diary.findById(id) ?: throw AppException.NotFound(ENTRY_NOT_FOUND)

    /** Every member may rate, also one who did not take part. */
    suspend fun rate(
        actor: Actor,
        id: DiaryEntryId,
        mood: Mood,
        comment: String?,
    ): DiaryEntry {
        val rating = DiaryRating(actor.id, mood, normalizedComment(comment), clock.instant())
        if (!diary.rate(id, rating)) throw AppException.NotFound(ENTRY_NOT_FOUND)
        log.info("Diary entry rated: {} by {}", id.value, actor.id.value)
        return get(id)
    }

    suspend fun delete(
        actor: Actor,
        id: DiaryEntryId,
    ) {
        requireParent(actor)
        if (!diary.delete(id)) throw AppException.NotFound(ENTRY_NOT_FOUND)
        log.info("Diary entry deleted: {} by {}", id.value, actor.id.value)
    }

    private fun requireParent(actor: Actor) {
        if (!actor.isParent) throw AppException.Forbidden("Nur für Eltern")
    }

    private companion object {
        const val ACTIVITY_NOT_FOUND = "Termin nicht gefunden"
        const val ENTRY_NOT_FOUND = "Tagebucheintrag nicht gefunden"
        const val CANCELLED = "Ein abgesagter Termin kann nicht erledigt werden"
        const val NOT_YET_HAPPENED = "Der Termin hat noch nicht stattgefunden"
        const val ALREADY_COMPLETED = "Der Termin ist bereits erledigt"
    }
}
