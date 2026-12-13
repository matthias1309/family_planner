package de.familyplanner.leisure.activity

import de.familyplanner.core.member.MemberId
import de.familyplanner.leisure.idea.IdeaId
import java.time.Instant
import java.time.LocalDate

/** Result of a conditional write on one activity. */
enum class ActivityChange { CHANGED, NOT_FOUND, WRONG_STATE, COMPLETED }

sealed interface PlanOutcome {
    data class Planned(
        val activity: Activity,
    ) : PlanOutcome

    data object IdeaNotFound : PlanOutcome

    data object IdeaNotApproved : PlanOutcome
}

/** Every write records its `schedule.entry.*` event in the same transaction (ADR-0016, ADR-0022). */
interface ActivityRepository {
    /** Inserts the activity and records `published`, only if the idea is APPROVED. */
    suspend fun plan(
        id: ActivityId,
        ideaId: IdeaId,
        plan: ActivityPlan,
        by: MemberId,
        at: Instant,
    ): PlanOutcome

    suspend fun findById(id: ActivityId): Activity?

    /** All activities whose last date is [today] or later, PLANNED and CANCELLED, unsorted. */
    suspend fun findFrom(today: LocalDate): List<Activity>

    /** PLANNED activities that started [today] or earlier and have no diary entry, unsorted. */
    suspend fun findDue(today: LocalDate): List<Activity>

    /** PLANNED only: replaces schedule and participants and records `published`. */
    suspend fun reschedule(
        id: ActivityId,
        plan: ActivityPlan,
        at: Instant,
    ): ActivityChange

    /** PLANNED -> CANCELLED and records `withdrawn`. */
    suspend fun cancel(
        id: ActivityId,
        at: Instant,
    ): ActivityChange
}
