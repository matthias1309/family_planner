package de.familyplanner.leisure.persistence

import de.familyplanner.core.member.MemberId
import de.familyplanner.leisure.idea.Idea
import de.familyplanner.leisure.idea.IdeaCost
import de.familyplanner.leisure.idea.IdeaDuration
import de.familyplanner.leisure.idea.IdeaId
import de.familyplanner.leisure.idea.IdeaInput
import de.familyplanner.leisure.idea.IdeaSetting
import de.familyplanner.leisure.idea.IdeaStatus
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import java.time.Instant

internal fun Idea.content() = IdeaInput(title, emoji, note, link, setting, cost, duration)

internal fun UpdateBuilder<*>.setContent(input: IdeaInput) {
    this[LeisureIdeasTable.title] = input.title
    this[LeisureIdeasTable.emoji] = input.emoji
    this[LeisureIdeasTable.note] = input.note
    this[LeisureIdeasTable.link] = input.link
    this[LeisureIdeasTable.setting] = input.setting?.name
    this[LeisureIdeasTable.cost] = input.cost?.name
    this[LeisureIdeasTable.duration] = input.duration?.name
}

internal fun ResultRow.toIdea(voters: List<MemberId>) =
    Idea(
        id = IdeaId(this[LeisureIdeasTable.id]),
        title = this[LeisureIdeasTable.title],
        emoji = this[LeisureIdeasTable.emoji],
        note = this[LeisureIdeasTable.note],
        link = this[LeisureIdeasTable.link],
        setting = this[LeisureIdeasTable.setting]?.let(IdeaSetting::valueOf),
        cost = this[LeisureIdeasTable.cost]?.let(IdeaCost::valueOf),
        duration = this[LeisureIdeasTable.duration]?.let(IdeaDuration::valueOf),
        status = IdeaStatus.valueOf(this[LeisureIdeasTable.status]),
        rejectionReason = this[LeisureIdeasTable.rejectionReason],
        authorId = MemberId(this[LeisureIdeasTable.authorId]),
        voterIds = voters,
        createdAt = Instant.ofEpochMilli(this[LeisureIdeasTable.createdAt]),
        updatedAt = Instant.ofEpochMilli(this[LeisureIdeasTable.updatedAt]),
        decidedAt = this[LeisureIdeasTable.decidedAt]?.let(Instant::ofEpochMilli),
    )
