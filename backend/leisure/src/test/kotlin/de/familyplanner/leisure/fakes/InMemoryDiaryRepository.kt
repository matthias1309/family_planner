package de.familyplanner.leisure.fakes

import de.familyplanner.leisure.activity.ActivityId
import de.familyplanner.leisure.diary.Completion
import de.familyplanner.leisure.diary.CompletionOutcome
import de.familyplanner.leisure.diary.DiaryEntry
import de.familyplanner.leisure.diary.DiaryEntryId
import de.familyplanner.leisure.diary.DiaryRating
import de.familyplanner.leisure.diary.DiaryRepository
import de.familyplanner.leisure.diary.completionBlocker
import de.familyplanner.leisure.idea.IdeaId

/** Same rules as the KDoc of [DiaryRepository]. */
class InMemoryDiaryRepository(
    private val activities: InMemoryActivityRepository,
    private val ideas: InMemoryIdeaRepository,
) : DiaryRepository {
    private val entries = mutableMapOf<DiaryEntryId, DiaryEntry>()

    init {
        activities.diary = this
    }

    override suspend fun complete(
        id: DiaryEntryId,
        completion: Completion,
    ): CompletionOutcome {
        val activity = activities.findById(completion.activityId) ?: return CompletionOutcome.ActivityNotFound
        activity.completionBlocker(completion.today)?.let { return it }
        val entry =
            DiaryEntry(
                id = id,
                activityId = activity.id,
                ideaId = activity.ideaId,
                title = activity.ideaTitle,
                emoji = activity.ideaEmoji,
                schedule = activity.schedule,
                participantIds = completion.participantIds,
                ratings = emptyList(),
                completedBy = completion.by,
                completedAt = completion.at,
            )
        entries[id] = entry
        ideas.clearVotes(activity.ideaId)
        return CompletionOutcome.Completed(entry)
    }

    override suspend fun findAll(): List<DiaryEntry> = entries.values.toList()

    override suspend fun findById(id: DiaryEntryId): DiaryEntry? = entries[id]

    override suspend fun rate(
        id: DiaryEntryId,
        rating: DiaryRating,
    ): Boolean {
        val entry = entries[id] ?: return false
        val others = entry.ratings.filterNot { it.memberId == rating.memberId }
        val ratings = (others + rating).sortedWith(compareBy<DiaryRating> { it.ratedAt }.thenBy { it.memberId.value })
        entries[id] = entry.copy(ratings = ratings)
        return true
    }

    override suspend fun delete(id: DiaryEntryId): Boolean = entries.remove(id) != null

    fun entryOf(activityId: ActivityId): DiaryEntryId? = entries.values.firstOrNull { it.activityId == activityId }?.id

    /** What `ON DELETE SET NULL` does when the idea and its activities are deleted. */
    fun detach(ideaId: IdeaId) {
        entries.replaceAll { _, entry -> if (entry.ideaId == ideaId) entry.copy(ideaId = null, activityId = null) else entry }
    }
}
