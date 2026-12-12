package de.familyplanner.leisure.persistence

import de.familyplanner.core.events.recordEvent
import de.familyplanner.core.member.MemberId
import de.familyplanner.core.persistence.dbQuery
import de.familyplanner.leisure.activity.withdrawn
import de.familyplanner.leisure.idea.Idea
import de.familyplanner.leisure.idea.IdeaChange
import de.familyplanner.leisure.idea.IdeaDeletion
import de.familyplanner.leisure.idea.IdeaId
import de.familyplanner.leisure.idea.IdeaInput
import de.familyplanner.leisure.idea.IdeaRepository
import de.familyplanner.leisure.idea.IdeaStatus
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.time.LocalDate

/** `dbQuery` transactions are serialised (pool size 1), so the conditional updates are race-free. */
class ExposedIdeaRepository(
    private val db: Database,
) : IdeaRepository {
    override suspend fun findAll(): List<Idea> =
        dbQuery(db) {
            val voters =
                LeisureIdeaVotesTable
                    .selectAll()
                    .orderBy(LeisureIdeaVotesTable.votedAt to SortOrder.ASC, LeisureIdeaVotesTable.memberId to SortOrder.ASC)
                    .groupBy({ it[LeisureIdeaVotesTable.ideaId] }, { MemberId(it[LeisureIdeaVotesTable.memberId]) })
            LeisureIdeasTable.selectAll().map { it.toIdea(voters[it[LeisureIdeasTable.id]].orEmpty()) }
        }

    override suspend fun findById(id: IdeaId): Idea? =
        dbQuery(db) {
            LeisureIdeasTable
                .selectAll()
                .where { LeisureIdeasTable.id eq id.value }
                .firstOrNull()
                ?.toIdea(votersOf(id))
        }

    override suspend fun create(idea: Idea) {
        dbQuery(db) {
            LeisureIdeasTable.insert {
                it[id] = idea.id.value
                it.setContent(idea.content())
                it[status] = idea.status.name
                it[rejectionReason] = idea.rejectionReason
                it[authorId] = idea.authorId.value
                it[decidedAt] = idea.decidedAt?.toEpochMilli()
                it[createdAt] = idea.createdAt.toEpochMilli()
                it[updatedAt] = idea.updatedAt.toEpochMilli()
            }
        }
    }

    override suspend fun updateContent(
        id: IdeaId,
        input: IdeaInput,
        at: Instant,
    ): IdeaChange =
        dbQuery(db) {
            val changed =
                LeisureIdeasTable.update({ LeisureIdeasTable.id eq id.value }) {
                    it.setContent(input)
                    it[updatedAt] = at.toEpochMilli()
                }
            if (changed > 0) publishPlanned(id, at)
            outcome(changed, id)
        }

    override suspend fun resubmit(
        id: IdeaId,
        author: MemberId,
        input: IdeaInput,
        at: Instant,
    ): IdeaChange =
        dbQuery(db) {
            val open = listOf(IdeaStatus.PENDING.name, IdeaStatus.REJECTED.name)
            val changed =
                LeisureIdeasTable.update({
                    (LeisureIdeasTable.id eq id.value) and
                        (LeisureIdeasTable.authorId eq author.value) and
                        (LeisureIdeasTable.status inList open)
                }) {
                    it.setContent(input)
                    it[status] = IdeaStatus.PENDING.name
                    it[rejectionReason] = null
                    it[decidedBy] = null
                    it[decidedAt] = null
                    it[updatedAt] = at.toEpochMilli()
                }
            outcome(changed, id)
        }

    override suspend fun decide(
        id: IdeaId,
        approve: Boolean,
        reason: String?,
        by: MemberId,
        at: Instant,
        seen: Instant,
    ): IdeaChange =
        dbQuery(db) {
            val changed =
                LeisureIdeasTable.update({
                    (LeisureIdeasTable.id eq id.value) and
                        (LeisureIdeasTable.status eq IdeaStatus.PENDING.name) and
                        (LeisureIdeasTable.updatedAt eq seen.toEpochMilli())
                }) {
                    it[status] = (if (approve) IdeaStatus.APPROVED else IdeaStatus.REJECTED).name
                    it[rejectionReason] = reason
                    it[decidedBy] = by.value
                    it[decidedAt] = at.toEpochMilli()
                    it[updatedAt] = at.toEpochMilli()
                }
            // Nothing changed although still pending: only the version can differ.
            if (changed == 0 && statusOf(id) == IdeaStatus.PENDING) IdeaChange.STALE else outcome(changed, id)
        }

    override suspend fun delete(
        id: IdeaId,
        today: LocalDate,
        at: Instant,
    ): IdeaDeletion =
        dbQuery(db) {
            when {
                statusOf(id) == null -> IdeaDeletion.NOT_FOUND
                hasUpcoming(id, today) -> IdeaDeletion.HAS_UPCOMING
                else -> {
                    plannedOf(id).forEach { recordEvent(it.id.withdrawn(at), at) }
                    LeisureIdeasTable.deleteWhere { LeisureIdeasTable.id eq id.value }
                    IdeaDeletion.DELETED
                }
            }
        }

    override suspend fun addVote(
        id: IdeaId,
        memberId: MemberId,
        at: Instant,
    ): IdeaChange =
        dbQuery(db) {
            when (statusOf(id)) {
                null -> IdeaChange.NOT_FOUND
                IdeaStatus.APPROVED -> {
                    LeisureIdeaVotesTable.insertIgnore {
                        it[ideaId] = id.value
                        it[this.memberId] = memberId.value
                        it[votedAt] = at.toEpochMilli()
                    }
                    IdeaChange.CHANGED
                }
                else -> IdeaChange.WRONG_STATE
            }
        }

    override suspend fun removeVote(
        id: IdeaId,
        memberId: MemberId,
    ): IdeaChange =
        dbQuery(db) {
            if (statusOf(id) == null) return@dbQuery IdeaChange.NOT_FOUND
            LeisureIdeaVotesTable.deleteWhere {
                (ideaId eq id.value) and (LeisureIdeaVotesTable.memberId eq memberId.value)
            }
            IdeaChange.CHANGED
        }

    private fun JdbcTransaction.statusOf(id: IdeaId): IdeaStatus? =
        LeisureIdeasTable
            .selectAll()
            .where { LeisureIdeasTable.id eq id.value }
            .firstOrNull()
            ?.let { IdeaStatus.valueOf(it[LeisureIdeasTable.status]) }

    /** For a conditional update: nothing changed means unknown idea or a state that does not allow it. */
    private fun JdbcTransaction.outcome(
        changed: Int,
        id: IdeaId,
    ): IdeaChange =
        when {
            changed > 0 -> IdeaChange.CHANGED
            statusOf(id) == null -> IdeaChange.NOT_FOUND
            else -> IdeaChange.WRONG_STATE
        }

    private fun JdbcTransaction.votersOf(id: IdeaId): List<MemberId> =
        LeisureIdeaVotesTable
            .selectAll()
            .where { LeisureIdeaVotesTable.ideaId eq id.value }
            .orderBy(LeisureIdeaVotesTable.votedAt to SortOrder.ASC, LeisureIdeaVotesTable.memberId to SortOrder.ASC)
            .map { MemberId(it[LeisureIdeaVotesTable.memberId]) }
}
