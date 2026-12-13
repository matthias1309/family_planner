package de.familyplanner.leisure.activity

import de.familyplanner.core.error.AppException
import de.familyplanner.core.events.EventNotifier
import de.familyplanner.core.events.dispatchSafely
import de.familyplanner.core.member.MemberRepository
import de.familyplanner.core.member.validatedParticipants
import de.familyplanner.core.time.schedule
import de.familyplanner.core.time.today
import de.familyplanner.leisure.idea.Actor
import de.familyplanner.leisure.idea.IDEA_NOT_FOUND
import de.familyplanner.leisure.idea.IdeaId
import org.slf4j.LoggerFactory
import java.time.Clock
import java.util.UUID

/** Planning, moving and cancelling activities (REQ-LEIS-010, -011). Order of checks: role, input, existence, state. */
class ActivityService(
    private val activities: ActivityRepository,
    private val members: MemberRepository,
    private val events: EventNotifier,
    private val clock: Clock,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val log = LoggerFactory.getLogger(ActivityService::class.java)

    /** Upcoming activities, cancelled ones included, so that participants learn about a cancellation. */
    suspend fun list(): List<Activity> = activities.findFrom(today(clock)).chronological()

    /** Activities that have happened and still wait to be completed (REQ-LEIS-020). */
    suspend fun due(actor: Actor): List<Activity> {
        requireParent(actor)
        return activities.findDue(today(clock)).chronological()
    }

    suspend fun plan(
        actor: Actor,
        ideaId: IdeaId,
        input: ActivityInput,
    ): Activity {
        requireParent(actor)
        val plan = checked(input)
        val outcome = activities.plan(ActivityId(newId()), ideaId, plan, actor.id, clock.instant())
        val activity =
            when (outcome) {
                is PlanOutcome.Planned -> outcome.activity
                PlanOutcome.IdeaNotFound -> throw AppException.NotFound(IDEA_NOT_FOUND)
                PlanOutcome.IdeaNotApproved -> throw AppException.Conflict(IDEA_NOT_APPROVED)
            }
        log.info("Activity planned: {} idea {} by {}", activity.id.value, ideaId.value, actor.id.value)
        events.dispatchSafely()
        return activity
    }

    suspend fun reschedule(
        actor: Actor,
        id: ActivityId,
        input: ActivityInput,
    ): Activity {
        requireParent(actor)
        val plan = checked(input)
        requireChanged(activities.reschedule(id, plan, clock.instant()), CANCELLED_LOCKED)
        log.info("Activity rescheduled: {} by {}", id.value, actor.id.value)
        events.dispatchSafely()
        return find(id)
    }

    suspend fun cancel(
        actor: Actor,
        id: ActivityId,
    ): Activity {
        requireParent(actor)
        requireChanged(activities.cancel(id, clock.instant()), ALREADY_CANCELLED)
        log.info("Activity cancelled: {} by {}", id.value, actor.id.value)
        events.dispatchSafely()
        return find(id)
    }

    private suspend fun checked(input: ActivityInput) =
        ActivityPlan(
            schedule(input.startDate, input.startTime, input.endDate, input.endTime),
            validatedParticipants(input.participantIds, members),
        )

    private suspend fun find(id: ActivityId): Activity = activities.findById(id) ?: throw AppException.NotFound(NOT_FOUND)

    private fun requireParent(actor: Actor) {
        if (!actor.isParent) throw AppException.Forbidden("Nur für Eltern")
    }

    private fun requireChanged(
        outcome: ActivityChange,
        wrongState: String,
    ) {
        val failure =
            when (outcome) {
                ActivityChange.NOT_FOUND -> AppException.NotFound(NOT_FOUND)
                ActivityChange.WRONG_STATE -> AppException.Conflict(wrongState)
                ActivityChange.COMPLETED -> AppException.Conflict(COMPLETED_LOCKED)
                ActivityChange.CHANGED -> null
            }
        failure?.let { throw it }
    }

    private companion object {
        const val NOT_FOUND = "Termin nicht gefunden"
        const val IDEA_NOT_APPROVED = "Nur freigegebene Ideen können eingeplant werden"
        const val CANCELLED_LOCKED = "Der Termin ist abgesagt"
        const val ALREADY_CANCELLED = "Der Termin ist bereits abgesagt"
        const val COMPLETED_LOCKED = "Der Termin ist bereits erledigt"
    }
}
