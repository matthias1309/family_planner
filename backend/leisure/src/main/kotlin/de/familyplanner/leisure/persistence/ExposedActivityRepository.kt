package de.familyplanner.leisure.persistence

import de.familyplanner.core.events.recordEvent
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.persistence.dbQuery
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
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.statements.UpdateStatement
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.time.LocalDate

/** `dbQuery` transactions are serialised (pool size 1), so check-then-write inside one block is race-free. */
class ExposedActivityRepository(
    private val db: Database,
) : ActivityRepository {
    override suspend fun plan(
        id: ActivityId,
        ideaId: IdeaId,
        plan: ActivityPlan,
        by: MemberId,
        at: Instant,
    ): PlanOutcome =
        dbQuery(db) {
            val idea =
                LeisureIdeasTable.selectAll().where { LeisureIdeasTable.id eq ideaId.value }.firstOrNull()
                    ?: return@dbQuery PlanOutcome.IdeaNotFound
            if (idea[LeisureIdeasTable.status] != IdeaStatus.APPROVED.name) return@dbQuery PlanOutcome.IdeaNotApproved
            LeisureActivitiesTable.insert {
                it[LeisureActivitiesTable.id] = id.value
                it[LeisureActivitiesTable.ideaId] = ideaId.value
                it.setSchedule(plan.schedule)
                it[status] = ActivityStatus.PLANNED.name
                it[createdBy] = by.value
                it[createdAt] = at.toEpochMilli()
                it[updatedAt] = at.toEpochMilli()
            }
            writeParticipants(id, plan.participantIds)
            val activity = checkNotNull(activityOf(id))
            recordEvent(activity.published(at), at)
            PlanOutcome.Planned(activity)
        }

    override suspend fun findById(id: ActivityId): Activity? = dbQuery(db) { activityOf(id) }

    override suspend fun findFrom(today: LocalDate): List<Activity> =
        dbQuery(db) { activitiesWhere(LeisureActivitiesTable.lastDate greaterEq today.toString()) }

    override suspend fun findDue(today: LocalDate): List<Activity> =
        dbQuery(db) {
            activitiesWhere(
                (LeisureActivitiesTable.status eq ActivityStatus.PLANNED.name) and
                    (LeisureActivitiesTable.startDate lessEq today.toString()) and
                    LeisureDiaryEntriesTable.id.isNull(),
            )
        }

    override suspend fun reschedule(
        id: ActivityId,
        plan: ActivityPlan,
        at: Instant,
    ): ActivityChange =
        dbQuery(db) {
            val outcome = updatePlanned(id, at) { it.setSchedule(plan.schedule) }
            if (outcome == ActivityChange.CHANGED) {
                writeParticipants(id, plan.participantIds)
                recordEvent(checkNotNull(activityOf(id)).published(at), at)
            }
            outcome
        }

    override suspend fun cancel(
        id: ActivityId,
        at: Instant,
    ): ActivityChange =
        dbQuery(db) {
            val outcome =
                updatePlanned(id, at) {
                    it[LeisureActivitiesTable.status] = ActivityStatus.CANCELLED.name
                    it[LeisureActivitiesTable.cancelledAt] = at.toEpochMilli()
                }
            if (outcome == ActivityChange.CHANGED) recordEvent(id.withdrawn(at), at)
            outcome
        }

    private fun JdbcTransaction.updatePlanned(
        id: ActivityId,
        at: Instant,
        change: LeisureActivitiesTable.(UpdateStatement) -> Unit,
    ): ActivityChange {
        if (activityOf(id)?.isCompleted == true) return ActivityChange.COMPLETED
        val changed =
            LeisureActivitiesTable.update({
                (LeisureActivitiesTable.id eq id.value) and (LeisureActivitiesTable.status eq ActivityStatus.PLANNED.name)
            }) {
                change(it)
                it[updatedAt] = at.toEpochMilli()
            }
        return when {
            changed > 0 -> ActivityChange.CHANGED
            activityOf(id) == null -> ActivityChange.NOT_FOUND
            else -> ActivityChange.WRONG_STATE
        }
    }

    private fun JdbcTransaction.activityOf(id: ActivityId): Activity? = activitiesWhere(LeisureActivitiesTable.id eq id.value).firstOrNull()
}
