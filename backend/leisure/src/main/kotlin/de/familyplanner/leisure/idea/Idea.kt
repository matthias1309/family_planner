package de.familyplanner.leisure.idea

import de.familyplanner.core.error.AppException
import de.familyplanner.core.error.validatedHttpUrl
import de.familyplanner.core.error.validatedName
import de.familyplanner.core.member.Actor
import de.familyplanner.core.member.MemberId
import java.time.Instant

const val IDEA_TITLE_MAX = 40
const val IDEA_EMOJI_MAX = 16
const val IDEA_NOTE_MAX = 500
const val IDEA_LINK_MAX = 500
const val IDEA_REJECTION_REASON_MAX = 200

@JvmInline
value class IdeaId(
    val value: String,
)

enum class IdeaStatus { PENDING, APPROVED, REJECTED }

enum class IdeaSetting { INDOOR, OUTDOOR, EITHER }

enum class IdeaCost { FREE, LOW, HIGH }

enum class IdeaDuration { SHORT, HALF_DAY, FULL_DAY, WEEKEND }

/** A leisure idea (REQ-LEIS-001); [voterIds] = members who gave a thumbs-up, oldest vote first. */
data class Idea(
    val id: IdeaId,
    val title: String,
    val emoji: String,
    val note: String?,
    val link: String?,
    val setting: IdeaSetting?,
    val cost: IdeaCost?,
    val duration: IdeaDuration?,
    val status: IdeaStatus,
    val rejectionReason: String?,
    val authorId: MemberId,
    val voterIds: List<MemberId>,
    val createdAt: Instant,
    val updatedAt: Instant,
    val decidedAt: Instant?,
)

/** What a caller wants to store; [validated] trims and checks it. */
data class IdeaInput(
    val title: String,
    val emoji: String,
    val note: String? = null,
    val link: String? = null,
    val setting: IdeaSetting? = null,
    val cost: IdeaCost? = null,
    val duration: IdeaDuration? = null,
)

/** Trims all texts, turns blank optional texts into null and checks all limits. */
fun validated(input: IdeaInput): IdeaInput {
    val title = validatedName(input.title, "Titel", IDEA_TITLE_MAX)
    val emoji = validatedName(input.emoji, "Symbol", IDEA_EMOJI_MAX)
    val note = input.note?.trim()?.takeIf { it.isNotEmpty() }
    if (note != null && note.length > IDEA_NOTE_MAX) {
        throw AppException.Validation("Notiz darf höchstens $IDEA_NOTE_MAX Zeichen lang sein")
    }
    val link = validatedHttpUrl(input.link, IDEA_LINK_MAX, "Ungültiger Link")
    return input.copy(title = title, emoji = emoji, note = note, link = link)
}

/** Approved ideas are public; pending and rejected ones only for their author and parents. */
fun Idea.isVisibleTo(actor: Actor): Boolean = status == IdeaStatus.APPROVED || actor.isParent || authorId == actor.id

/** Approved by votes (desc), then newest; then pending, then rejected (newest first). Ties by id. */
fun List<Idea>.byPopularity(): List<Idea> =
    sortedWith(
        compareBy<Idea> { it.status.listRank() }
            .thenByDescending { if (it.status == IdeaStatus.APPROVED) it.voterIds.size else 0 }
            .thenByDescending { it.createdAt }
            .thenBy { it.id.value },
    )

private fun IdeaStatus.listRank() =
    when (this) {
        IdeaStatus.APPROVED -> 0
        IdeaStatus.PENDING -> 1
        IdeaStatus.REJECTED -> 2
    }
