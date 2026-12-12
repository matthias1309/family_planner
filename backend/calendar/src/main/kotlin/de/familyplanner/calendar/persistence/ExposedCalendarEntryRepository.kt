package de.familyplanner.calendar.persistence

import de.familyplanner.calendar.entry.CalendarEntry
import de.familyplanner.calendar.entry.CalendarEntryId
import de.familyplanner.calendar.entry.CalendarEntryRepository
import de.familyplanner.calendar.entry.EntryChange
import de.familyplanner.calendar.entry.EntryContent
import de.familyplanner.calendar.entry.EntryOrigin
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.persistence.dbQuery
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.time.LocalDate

/**
 * `dbQuery` transactions are serialised (pool size 1), so check-then-write inside one block is race-free. That also
 * covers the upsert by source: the partial unique index of the migration is not known to Exposed.
 */
class ExposedCalendarEntryRepository(
    private val db: Database,
) : CalendarEntryRepository {
    override suspend fun findTouching(
        from: LocalDate,
        to: LocalDate,
    ): List<CalendarEntry> =
        dbQuery(db) {
            entriesWhere(
                (CalendarEntriesTable.startDate lessEq to.toString()) and
                    (CalendarEntriesTable.lastDate greaterEq from.toString()),
            )
        }

    override suspend fun findById(id: CalendarEntryId): CalendarEntry? =
        dbQuery(db) { entriesWhere(CalendarEntriesTable.id eq id.value).firstOrNull() }

    override suspend fun create(
        entry: CalendarEntry,
        by: MemberId,
    ) {
        dbQuery(db) {
            val content = EntryContent(entry.title, entry.emoji, entry.note, entry.schedule, entry.participantIds)
            insertEntry(entry.id, entry.origin, content, entry.createdAt, by)
        }
    }

    override suspend fun updateFree(
        id: CalendarEntryId,
        content: EntryContent,
        at: Instant,
    ): EntryChange =
        dbQuery(db) {
            val changed =
                CalendarEntriesTable.update({ freeEntry(id) }) {
                    it.setContent(content)
                    it[updatedAt] = at.toEpochMilli()
                }
            if (changed > 0) writeParticipants(id, content.participantIds)
            outcome(changed, id)
        }

    override suspend fun deleteFree(id: CalendarEntryId): EntryChange =
        dbQuery(db) { outcome(CalendarEntriesTable.deleteWhere { freeEntry(id) }, id) }

    override suspend fun upsertFromSource(
        newId: CalendarEntryId,
        origin: EntryOrigin,
        content: EntryContent,
        at: Instant,
    ) {
        dbQuery(db) {
            val existing =
                CalendarEntriesTable
                    .selectAll()
                    .where { fromSource(origin.source, origin.sourceId) }
                    .firstOrNull()
                    ?.let { CalendarEntryId(it[CalendarEntriesTable.id]) }
            if (existing == null) {
                insertEntry(newId, origin, content, at, null)
            } else {
                CalendarEntriesTable.update({ CalendarEntriesTable.id eq existing.value }) {
                    it.setContent(content)
                    it.setOrigin(origin)
                    it[updatedAt] = at.toEpochMilli()
                }
                writeParticipants(existing, content.participantIds)
            }
        }
    }

    override suspend fun deleteFromSource(
        source: String,
        sourceId: String,
    ) {
        dbQuery(db) { CalendarEntriesTable.deleteWhere { fromSource(source, sourceId) } }
    }

    private fun freeEntry(id: CalendarEntryId): Op<Boolean> =
        (CalendarEntriesTable.id eq id.value) and CalendarEntriesTable.originSource.isNull()

    private fun fromSource(
        source: String,
        sourceId: String,
    ): Op<Boolean> = (CalendarEntriesTable.originSource eq source) and (CalendarEntriesTable.originSourceId eq sourceId)

    /** For a conditional write on free entries: nothing changed means unknown or owned by another module. */
    private fun JdbcTransaction.outcome(
        changed: Int,
        id: CalendarEntryId,
    ): EntryChange =
        when {
            changed > 0 -> EntryChange.CHANGED
            entriesWhere(CalendarEntriesTable.id eq id.value).isEmpty() -> EntryChange.NOT_FOUND
            else -> EntryChange.FROM_SOURCE
        }

    private fun JdbcTransaction.insertEntry(
        id: CalendarEntryId,
        origin: EntryOrigin?,
        content: EntryContent,
        at: Instant,
        by: MemberId?,
    ) {
        CalendarEntriesTable.insert {
            it[CalendarEntriesTable.id] = id.value
            it.setContent(content)
            it.setOrigin(origin)
            it[createdBy] = by?.value
            it[createdAt] = at.toEpochMilli()
            it[updatedAt] = at.toEpochMilli()
        }
        writeParticipants(id, content.participantIds)
    }

    private fun JdbcTransaction.writeParticipants(
        id: CalendarEntryId,
        participants: List<MemberId>,
    ) {
        CalendarParticipantsTable.deleteWhere { entryId eq id.value }
        participants.forEachIndexed { index, member ->
            CalendarParticipantsTable.insert {
                it[entryId] = id.value
                it[memberId] = member.value
                it[position] = index
            }
        }
    }

    private fun JdbcTransaction.entriesWhere(condition: Op<Boolean>): List<CalendarEntry> {
        val rows = CalendarEntriesTable.selectAll().where { condition }.toList()
        if (rows.isEmpty()) return emptyList()
        val participants =
            CalendarParticipantsTable
                .selectAll()
                .where { CalendarParticipantsTable.entryId inList rows.map { it[CalendarEntriesTable.id] } }
                .orderBy(CalendarParticipantsTable.position, SortOrder.ASC)
                .groupBy({ it[CalendarParticipantsTable.entryId] }, { MemberId(it[CalendarParticipantsTable.memberId]) })
        return rows.map { it.toEntry(participants[it[CalendarEntriesTable.id]].orEmpty()) }
    }
}
