package de.familyplanner.leisure.fakes

import de.familyplanner.core.events.DomainEvent
import de.familyplanner.core.member.MemberId
import de.familyplanner.leisure.activity.Activity
import de.familyplanner.leisure.activity.ActivityChange
import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.activity.ActivityPlan
import de.familyplanner.leisure.activity.ActivityRepository
import de.familyplanner.leisure.activity.ActivityStatus
import de.familyplanner.leisure.activity.PlanOutcome
import de.familyplanner.leisure.activity.published
import de.familyplanner.leisure.activity.withdrawn
import de.familyplanner.leisure.idea.IdeaId
import de.familyplanner.leisure.idea.IdeaStatus
import java.time.Instant
import java.time.LocalDate

/** Same rules as the KDoc of [ActivityRepository]; [events] is what the real repository would log. */
class InMemoryActivityRepository(
    private val ideas: InMemoryIdeaRepository,
) : ActivityRepository {
    private val activities = mutableMapOf<ActivityId, Activity>()
    val events = mutableListOf<DomainEvent>()

    /** Set by [InMemoryDiaryRepository]; stands for the left join on the diary table. */
    var diary: InMemoryDiaryRepository? = null

    init {
        ideas.activities = this
    }

    override suspend fun plan(
        id: ActivityId,
        ideaId: IdeaId,
        plan: ActivityPlan,
        by: MemberId,
        at: Instant,
    ): PlanOutcome {
        val idea = ideas.findById(ideaId) ?: return PlanOutcome.IdeaNotFound
        if (idea.status != IdeaStatus.APPROVED) return PlanOutcome.IdeaNotApproved
        val activity =
            Activity(
                id = id,
                ideaId = ideaId,
                ideaTitle = idea.title,
                ideaEmoji = idea.emoji,
                schedule = plan.schedule,
                participantIds = plan.participantIds,
                status = ActivityStatus.PLANNED,
                createdAt = at,
                updatedAt = at,
                cancelledAt = null,
            )
        activities[id] = activity
        events += activity.published(at)
        return PlanOutcome.Planned(activity)
    }

    override suspend fun findById(id: ActivityId): Activity? = activities[id]?.withCurrentIdea()

    override suspend fun findFrom(today: LocalDate): List<Activity> =
        activities.values.filter { it.schedule.isUpcoming(today) }.map { it.withCurrentIdea() }

    override suspend fun findDue(today: LocalDate): List<Activity> =
        activities.values
            .filter { it.status == ActivityStatus.PLANNED && !it.schedule.startDate.isAfter(today) && !it.isDone() }
            .map { it.withCurrentIdea() }

    override suspend fun reschedule(
        id: ActivityId,
        plan: ActivityPlan,
        at: Instant,
    ): ActivityChange =
        changePlanned(id) {
            val moved = it.copy(schedule = plan.schedule, participantIds = plan.participantIds, updatedAt = at)
            events += moved.withCurrentIdea().published(at)
            moved
        }

    override suspend fun cancel(
        id: ActivityId,
        at: Instant,
    ): ActivityChange =
        changePlanned(id) {
            events += id.withdrawn(at)
            it.copy(status = ActivityStatus.CANCELLED, cancelledAt = at, updatedAt = at)
        }

    fun hasUpcoming(
        ideaId: IdeaId,
        today: LocalDate,
    ): Boolean = planned(ideaId).any { it.schedule.isUpcoming(today) && !it.isDone() }

    suspend fun republish(
        ideaId: IdeaId,
        at: Instant,
    ) {
        planned(ideaId).forEach { events += it.withCurrentIdea().published(at) }
    }

    fun removeWithIdea(
        ideaId: IdeaId,
        at: Instant,
    ) {
        planned(ideaId).forEach { events += it.id.withdrawn(at) }
        diary?.detach(ideaId)
        activities.values.removeAll { it.ideaId == ideaId }
    }

    private fun planned(ideaId: IdeaId) = activities.values.filter { it.ideaId == ideaId && it.status == ActivityStatus.PLANNED }

    private fun Activity.isDone() = diary?.entryOf(id) != null

    private suspend fun Activity.withCurrentIdea(): Activity {
        val idea = checkNotNull(ideas.findById(ideaId))
        return copy(ideaTitle = idea.title, ideaEmoji = idea.emoji, diaryEntryId = diary?.entryOf(id))
    }

    private suspend fun changePlanned(
        id: ActivityId,
        update: suspend (Activity) -> Activity,
    ): ActivityChange {
        val activity = activities[id] ?: return ActivityChange.NOT_FOUND
        if (activity.isDone()) return ActivityChange.COMPLETED
        if (activity.status != ActivityStatus.PLANNED) return ActivityChange.WRONG_STATE
        activities[id] = update(activity)
        return ActivityChange.CHANGED
    }
}
