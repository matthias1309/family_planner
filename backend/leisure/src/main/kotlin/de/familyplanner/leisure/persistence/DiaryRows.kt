package de.familyplanner.leisure.persistence

import de.familyplanner.core.member.MemberId
import de.familyplanner.core.time.formatTime
import de.familyplanner.leisure.activity.Activity
import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.diary.Completion
import de.familyplanner.leisure.diary.DiaryEntry
import de.familyplanner.leisure.diary.DiaryEntryId
import de.familyplanner.leisure.diary.DiaryRating
import de.familyplanner.leisure.diary.Mood
import de.familyplanner.leisure.idea.IdeaId
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Instant

/** Entries matching [condition] (all if null) with their participants and ratings. */
internal fun JdbcTransaction.entriesWhere(condition: Op<Boolean>?): List<DiaryEntry> {
    val query = LeisureDiaryEntriesTable.selectAll()
    val rows = (condition?.let { query.where { it } } ?: query).toList()
    if (rows.isEmpty()) return emptyList()
    val ids = rows.map { it[LeisureDiaryEntriesTable.id] }
    val participants = participantsOf(ids)
    val ratings = ratingsOf(ids)
    return rows.map {
        val id = it[LeisureDiaryEntriesTable.id]
        it.toEntry(participants[id].orEmpty(), ratings[id].orEmpty())
    }
}

private fun JdbcTransaction.participantsOf(ids: List<String>): Map<String, List<MemberId>> =
    LeisureDiaryParticipantsTable
        .selectAll()
        .where { LeisureDiaryParticipantsTable.entryId inList ids }
        .orderBy(LeisureDiaryParticipantsTable.position, SortOrder.ASC)
        .groupBy(
            { it[LeisureDiaryParticipantsTable.entryId] },
            { MemberId(it[LeisureDiaryParticipantsTable.memberId]) },
        )

private fun JdbcTransaction.ratingsOf(ids: List<String>): Map<String, List<DiaryRating>> =
    LeisureDiaryRatingsTable
        .selectAll()
        .where { LeisureDiaryRatingsTable.entryId inList ids }
        .orderBy(LeisureDiaryRatingsTable.ratedAt to SortOrder.ASC, LeisureDiaryRatingsTable.memberId to SortOrder.ASC)
        .groupBy({ it[LeisureDiaryRatingsTable.entryId] }, { it.toRating() })

/** Copies the activity into a new entry and stores the confirmed participants. */
internal fun JdbcTransaction.insertEntry(
    id: DiaryEntryId,
    activity: Activity,
    completion: Completion,
) {
    LeisureDiaryEntriesTable.insert {
        it[LeisureDiaryEntriesTable.id] = id.value
        it[activityId] = activity.id.value
        it[ideaId] = activity.ideaId.value
        it[title] = activity.ideaTitle
        it[emoji] = activity.ideaEmoji
        it[startDate] = activity.schedule.startDate.toString()
        it[startTime] = activity.schedule.startTime?.let(::formatTime)
        it[endDate] = activity.schedule.endDate?.toString()
        it[endTime] = activity.schedule.endTime?.let(::formatTime)
        it[completedBy] = completion.by.value
        it[completedAt] = completion.at.toEpochMilli()
    }
    completion.participantIds.forEachIndexed { index, member ->
        LeisureDiaryParticipantsTable.insert {
            it[entryId] = id.value
            it[memberId] = member.value
            it[position] = index
        }
    }
}

private fun ResultRow.toRating() =
    DiaryRating(
        memberId = MemberId(this[LeisureDiaryRatingsTable.memberId]),
        mood = Mood.valueOf(this[LeisureDiaryRatingsTable.mood]),
        comment = this[LeisureDiaryRatingsTable.comment],
        ratedAt = Instant.ofEpochMilli(this[LeisureDiaryRatingsTable.ratedAt]),
    )

private fun ResultRow.toEntry(
    participants: List<MemberId>,
    ratings: List<DiaryRating>,
) = DiaryEntry(
    id = DiaryEntryId(this[LeisureDiaryEntriesTable.id]),
    activityId = this[LeisureDiaryEntriesTable.activityId]?.let(::ActivityId),
    ideaId = this[LeisureDiaryEntriesTable.ideaId]?.let(::IdeaId),
    title = this[LeisureDiaryEntriesTable.title],
    emoji = this[LeisureDiaryEntriesTable.emoji],
    schedule =
        scheduleOf(
            this[LeisureDiaryEntriesTable.startDate],
            this[LeisureDiaryEntriesTable.startTime],
            this[LeisureDiaryEntriesTable.endDate],
            this[LeisureDiaryEntriesTable.endTime],
        ),
    participantIds = participants,
    ratings = ratings,
    completedBy = this[LeisureDiaryEntriesTable.completedBy]?.let(::MemberId),
    completedAt = Instant.ofEpochMilli(this[LeisureDiaryEntriesTable.completedAt]),
)
