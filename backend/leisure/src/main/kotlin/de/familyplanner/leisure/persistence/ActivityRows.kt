package de.familyplanner.leisure.persistence

import de.familyplanner.core.events.recordEvent
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.time.Schedule
import de.familyplanner.core.time.formatTime
import de.familyplanner.leisure.activity.Activity
import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.activity.ActivityStatus
import de.familyplanner.leisure.activity.published
import de.familyplanner.leisure.diary.DiaryEntryId
import de.familyplanner.leisure.idea.IdeaId
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.innerJoin
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Activities with their diary entry if completed; `activity_id` is unique, so no row is duplicated. */
private fun activitiesWithEntry() =
    LeisureActivitiesTable.join(
        LeisureDiaryEntriesTable,
        JoinType.LEFT,
        LeisureActivitiesTable.id,
        LeisureDiaryEntriesTable.activityId,
    )

/** Activities matching [condition] with their idea's title and symbol and their participants. */
internal fun JdbcTransaction.activitiesWhere(condition: Op<Boolean>): List<Activity> {
    val rows =
        activitiesWithEntry()
            .innerJoin(LeisureIdeasTable, { LeisureActivitiesTable.ideaId }, { LeisureIdeasTable.id })
            .selectAll()
            .where { condition }
            .toList()
    if (rows.isEmpty()) return emptyList()
    val participants =
        LeisureActivityParticipantsTable
            .selectAll()
            .where { LeisureActivityParticipantsTable.activityId inList rows.map { it[LeisureActivitiesTable.id] } }
            .orderBy(LeisureActivityParticipantsTable.position, SortOrder.ASC)
            .groupBy(
                { it[LeisureActivityParticipantsTable.activityId] },
                { MemberId(it[LeisureActivityParticipantsTable.memberId]) },
            )
    return rows.map { it.toActivity(participants[it[LeisureActivitiesTable.id]].orEmpty()) }
}

internal fun JdbcTransaction.writeParticipants(
    id: ActivityId,
    participants: List<MemberId>,
) {
    LeisureActivityParticipantsTable.deleteWhere { activityId eq id.value }
    participants.forEachIndexed { index, member ->
        LeisureActivityParticipantsTable.insert {
            it[activityId] = id.value
            it[memberId] = member.value
            it[position] = index
        }
    }
}

internal fun JdbcTransaction.plannedOf(ideaId: IdeaId): List<Activity> =
    activitiesWhere(
        (LeisureActivitiesTable.ideaId eq ideaId.value) and
            (LeisureActivitiesTable.status eq ActivityStatus.PLANNED.name),
    )

/** Records the current state of every planned activity of the idea. */
internal fun JdbcTransaction.publishPlanned(
    ideaId: IdeaId,
    at: Instant,
) {
    plannedOf(ideaId).forEach { recordEvent(it.published(at), at) }
}

internal fun JdbcTransaction.hasUpcoming(
    ideaId: IdeaId,
    today: LocalDate,
): Boolean =
    activitiesWithEntry()
        .selectAll()
        .where {
            LeisureDiaryEntriesTable.id.isNull() and
                (LeisureActivitiesTable.ideaId eq ideaId.value) and
                (LeisureActivitiesTable.status eq ActivityStatus.PLANNED.name) and
                (LeisureActivitiesTable.lastDate greaterEq today.toString())
        }.count() > 0

internal fun UpdateBuilder<*>.setSchedule(schedule: Schedule) {
    this[LeisureActivitiesTable.startDate] = schedule.startDate.toString()
    this[LeisureActivitiesTable.startTime] = schedule.startTime?.let(::formatTime)
    this[LeisureActivitiesTable.endDate] = schedule.endDate?.toString()
    this[LeisureActivitiesTable.endTime] = schedule.endTime?.let(::formatTime)
    this[LeisureActivitiesTable.lastDate] = schedule.lastDate.toString()
}

private fun ResultRow.toActivity(participants: List<MemberId>) =
    Activity(
        id = ActivityId(this[LeisureActivitiesTable.id]),
        ideaId = IdeaId(this[LeisureActivitiesTable.ideaId]),
        ideaTitle = this[LeisureIdeasTable.title],
        ideaEmoji = this[LeisureIdeasTable.emoji],
        schedule =
            scheduleOf(
                this[LeisureActivitiesTable.startDate],
                this[LeisureActivitiesTable.startTime],
                this[LeisureActivitiesTable.endDate],
                this[LeisureActivitiesTable.endTime],
            ),
        participantIds = participants,
        status = ActivityStatus.valueOf(this[LeisureActivitiesTable.status]),
        createdAt = Instant.ofEpochMilli(this[LeisureActivitiesTable.createdAt]),
        updatedAt = Instant.ofEpochMilli(this[LeisureActivitiesTable.updatedAt]),
        cancelledAt = this[LeisureActivitiesTable.cancelledAt]?.let(Instant::ofEpochMilli),
        diaryEntryId = getOrNull(LeisureDiaryEntriesTable.id)?.let(::DiaryEntryId),
    )

/** The stored ISO strings of a schedule. */
internal fun scheduleOf(
    startDate: String,
    startTime: String?,
    endDate: String?,
    endTime: String?,
) = Schedule(
    LocalDate.parse(startDate),
    startTime?.let(LocalTime::parse),
    endDate?.let(LocalDate::parse),
    endTime?.let(LocalTime::parse),
)
