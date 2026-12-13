package de.familyplanner.leisure.persistence

import de.familyplanner.core.persistence.dbQuery
import de.familyplanner.leisure.diary.Completion
import de.familyplanner.leisure.diary.CompletionOutcome
import de.familyplanner.leisure.diary.DiaryEntry
import de.familyplanner.leisure.diary.DiaryEntryId
import de.familyplanner.leisure.diary.DiaryRating
import de.familyplanner.leisure.diary.DiaryRepository
import de.familyplanner.leisure.diary.completionBlocker
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

/** `dbQuery` transactions are serialised (pool size 1); the unique `activity_id` is the second guard. */
class ExposedDiaryRepository(
    private val db: Database,
) : DiaryRepository {
    override suspend fun complete(
        id: DiaryEntryId,
        completion: Completion,
    ): CompletionOutcome =
        dbQuery(db) {
            val activity =
                activitiesWhere(LeisureActivitiesTable.id eq completion.activityId.value).firstOrNull()
                    ?: return@dbQuery CompletionOutcome.ActivityNotFound
            activity.completionBlocker(completion.today)?.let { return@dbQuery it }
            insertEntry(id, activity, completion)
            LeisureIdeaVotesTable.deleteWhere { ideaId eq activity.ideaId.value }
            CompletionOutcome.Completed(entriesWhere(LeisureDiaryEntriesTable.id eq id.value).single())
        }

    override suspend fun findAll(): List<DiaryEntry> = dbQuery(db) { entriesWhere(null) }

    override suspend fun findById(id: DiaryEntryId): DiaryEntry? =
        dbQuery(db) { entriesWhere(LeisureDiaryEntriesTable.id eq id.value).firstOrNull() }

    override suspend fun rate(
        id: DiaryEntryId,
        rating: DiaryRating,
    ): Boolean =
        dbQuery(db) {
            if (LeisureDiaryEntriesTable.selectAll().where { LeisureDiaryEntriesTable.id eq id.value }.empty()) {
                return@dbQuery false
            }
            LeisureDiaryRatingsTable.upsert {
                it[entryId] = id.value
                it[memberId] = rating.memberId.value
                it[mood] = rating.mood.name
                it[comment] = rating.comment
                it[ratedAt] = rating.ratedAt.toEpochMilli()
            }
            true
        }

    override suspend fun delete(id: DiaryEntryId): Boolean =
        dbQuery(db) { LeisureDiaryEntriesTable.deleteWhere { LeisureDiaryEntriesTable.id eq id.value } > 0 }
}
